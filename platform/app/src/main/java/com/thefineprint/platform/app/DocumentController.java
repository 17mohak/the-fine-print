package com.thefineprint.platform.app;

import com.thefineprint.platform.app.ApiException.Problem;
import com.thefineprint.platform.app.Composition.ModelReview;
import com.thefineprint.platform.app.ProcessedDocument.ModelReviewed;
import com.thefineprint.platform.documents.DocumentStore;
import com.thefineprint.platform.documents.StoreLimits;
import com.thefineprint.platform.documents.StoredDocument;
import com.thefineprint.platform.documents.StoredDocument.Stage;
import com.thefineprint.platform.documents.UploadRejected;
import com.thefineprint.platform.identityaccess.WorkspaceId;
import com.thefineprint.platform.modelgateway.ClauseReview;
import com.thefineprint.platform.modelgateway.ModelException;
import com.thefineprint.platform.provenance.EvidenceAnchor;
import com.thefineprint.platform.provenance.EvidenceVerifier;
import com.thefineprint.platform.provenance.QuoteCheck;
import com.thefineprint.platform.understand.Analysis;
import com.thefineprint.platform.understand.DocumentAnalyser;
import com.thefineprint.platform.understand.DocumentAnalyser.Proposal;
import com.thefineprint.platform.workerbroker.DocumentWorker;
import com.thefineprint.platform.workerbroker.WorkerException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The API of the web application. Every operation starts from the caller's own workspace. */
@RestController
@RequestMapping(path = "/api/v1", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.IMAGE_PNG_VALUE})
class DocumentController {

    private static final Logger LOG = LoggerFactory.getLogger(DocumentController.class);
    private static final int MAX_HITS = 100;
    private static final int MAX_QUERY = 200;
    private static final int MAX_QUOTE = 2000;

    record SearchRequest(String query) {
    }

    record QuoteRequest(String quote) {
    }

    record ConsentRequest(boolean consent) {
    }

    private final DocumentStore<ProcessedDocument> store;
    private final DocumentProcessor processor;
    private final DocumentAnalyser analyser;
    private final EvidenceVerifier verifier;
    private final DocumentWorker worker;
    private final Workspaces workspaces;
    private final Optional<ClauseReview> reviewer;
    private final ServiceSettings settings;
    private final Semaphore uploads;
    private final Semaphore reviews = new Semaphore(2);

    DocumentController(DocumentStore<ProcessedDocument> store, DocumentProcessor processor, DocumentAnalyser analyser,
            EvidenceVerifier verifier, DocumentWorker worker, Workspaces workspaces, ModelReview modelReview,
            ServiceSettings settings) {
        this.store = store;
        this.processor = processor;
        this.analyser = analyser;
        this.verifier = verifier;
        this.worker = worker;
        this.workspaces = workspaces;
        this.reviewer = modelReview.reviewer();
        this.settings = settings;
        this.uploads = new Semaphore(settings.uploads().concurrent());
    }

    @GetMapping("/workspace")
    Views.Workspace workspace(HttpServletRequest request) {
        Optional<WorkspaceId> owner = workspaces.current(request);
        StoreLimits limits = store.limits();
        return new Views.Workspace(new Views.Limits(limits.maxFileBytes(), settings.uploads().maxPages(),
                limits.maxDocumentsPerWorkspace(), limits.idleTime().toMinutes(), limits.maximumTime().toMinutes()),
                worker.readsScans(), reviewer.map(ClauseReview::providerName).orElse(null),
                settings.hostedBy().isBlank() ? null : settings.hostedBy(),
                owner.flatMap(store::expiry).orElse(null),
                owner.map(store::list).orElse(List.of()).stream().map(Views.Status::of).toList());
    }

    /** Ends the session: erases every document at once and withdraws the cookie. */
    @DeleteMapping("/workspace")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void end(HttpServletRequest request, HttpServletResponse response) {
        workspaces.current(request).ifPresent(store::removeAll);
        workspaces.close(response);
    }

    /** The body is the file itself, so that no part of it is ever written to a temporary file. */
    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Views.Status upload(HttpServletRequest request, HttpServletResponse response) throws IOException {
        byte[] content = read(request);
        // A cookie whose workspace has gone is replaced, so an old token is not used again.
        Optional<WorkspaceId> existing = workspaces.current(request).filter(w -> store.expiry(w).isPresent());
        Workspaces.Fresh fresh = existing.isPresent() ? null : workspaces.create();
        WorkspaceId owner = existing.orElseGet(() -> fresh.id());
        StoredDocument<ProcessedDocument> document;
        try {
            document = store.add(owner, fileName(request.getHeader("X-File-Name")), content);
        } catch (UploadRejected e) {
            throw new ApiException(Problem.of(e.reason().name()));
        }
        if (!processor.submit(document)) {
            store.remove(owner, document.id());
            throw new ApiException(Problem.SERVICE_FULL);
        }
        if (fresh != null) {
            workspaces.give(fresh, response);
        }
        return Views.Status.of(document);
    }

    @GetMapping("/documents/{id}")
    Views.Status status(@PathVariable String id, HttpServletRequest request) {
        return Views.Status.of(own(id, request));
    }

    @DeleteMapping("/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable String id, HttpServletRequest request) {
        if (!workspaces.current(request).map(w -> store.remove(w, id)).orElse(false)) {
            throw new ApiException(Problem.NOT_FOUND);
        }
    }

    @GetMapping("/documents/{id}/content")
    Views.Content content(@PathVariable String id, HttpServletRequest request) {
        return Views.Content.of(ready(own(id, request)).analysis());
    }

    @GetMapping("/documents/{id}/analysis")
    Views.Report analysis(@PathVariable String id, HttpServletRequest request) {
        return Views.Report.of(ready(own(id, request)));
    }

    @GetMapping("/documents/{id}/pages/{page}/image")
    ResponseEntity<byte[]> pageImage(@PathVariable String id, @PathVariable int page, HttpServletRequest request) {
        StoredDocument<ProcessedDocument> document = own(id, request);
        int pages = ready(document).analysis().document().canonical().source().pages().size();
        if (page < 1 || page > pages) {
            throw new ApiException(Problem.NOT_FOUND);
        }
        try {
            return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                    .body(processor.pageImage(document, page, pages));
        } catch (WorkerException e) {
            throw new ApiException(Problem.of(e.reason().name()));
        }
    }

    @PostMapping("/documents/{id}/search")
    Views.SearchResult search(@PathVariable String id, @RequestBody SearchRequest body, HttpServletRequest request) {
        Analysis analysis = ready(own(id, request)).analysis();
        String query = required(body.query(), MAX_QUERY);
        List<EvidenceAnchor> hits = verifier.search(analysis.document().canonical(), query, MAX_HITS + 1);
        return new Views.SearchResult(hits.stream().limit(MAX_HITS)
                .map(h -> Views.Hit.of(analysis.document(), h)).toList(), hits.size() > MAX_HITS);
    }

    @PostMapping("/documents/{id}/check-quote")
    Views.QuoteAnswer checkQuote(@PathVariable String id, @RequestBody QuoteRequest body,
            HttpServletRequest request) {
        Analysis analysis = ready(own(id, request)).analysis();
        String quote = required(body.quote(), MAX_QUOTE).replaceAll("^[\"“”]+|[\"“”]+$", "");
        QuoteCheck check = verifier.check(analysis.document().canonical(), required(quote, MAX_QUOTE));
        return new Views.QuoteAnswer(check.outcome(),
                check.places().stream().limit(MAX_HITS)
                        .map(p -> Views.Passage.of(analysis.document(), p)).toList(),
                check.nearMiss().stream().limit(MAX_HITS)
                        .map(p -> Views.Passage.of(analysis.document(), p)).toList(),
                analysis.unreadPages());
    }

    /** Sends the document's text to the configured provider. Only ever done when the reader agrees in this request. */
    @PostMapping("/documents/{id}/model-review")
    Views.Report modelReview(@PathVariable String id, @RequestBody ConsentRequest body, HttpServletRequest request) {
        ClauseReview review = reviewer.orElseThrow(() -> new ApiException(Problem.MODEL_UNAVAILABLE));
        StoredDocument<ProcessedDocument> document = own(id, request);
        ProcessedDocument before = ready(document);
        if (!body.consent()) {
            throw new ApiException(Problem.CONSENT_NEEDED);
        }
        if (!reviews.tryAcquire()) {
            throw new ApiException(Problem.BUSY);
        }
        try {
            ClauseReview.Result result = review.review(before.analysis().document());
            Analysis extended = analyser.withProposals(before.analysis(), result.suggestions().stream()
                    .map(s -> new Proposal(s.category(), s.title(), s.explanation(), s.quote(), s.clauseId()))
                    .toList());
            ProcessedDocument after = new ProcessedDocument(extended, Optional.of(new ModelReviewed(
                    review.providerName(), result.clausesSent(), result.clausesTotal(),
                    result.suggestions().size())));
            document.replaceResult(after);
            return Views.Report.of(after);
        } catch (ModelException e) {
            LOG.warn("model review failed reason={}", e.reason());
            throw new ApiException(Problem.MODEL_FAILED);
        } finally {
            reviews.release();
        }
    }

    private StoredDocument<ProcessedDocument> own(String id, HttpServletRequest request) {
        return workspaces.current(request).flatMap(w -> store.find(w, id))
                .orElseThrow(() -> new ApiException(Problem.NOT_FOUND));
    }

    private static ProcessedDocument ready(StoredDocument<ProcessedDocument> document) {
        if (document.stage() == Stage.FAILED) {
            throw new ApiException(Problem.of(document.failure()));
        }
        return document.result().orElseThrow(() -> new ApiException(Problem.NOT_READY));
    }

    private static String required(String text, int longest) {
        if (text == null || text.isBlank() || text.length() > longest) {
            throw new ApiException(Problem.BAD_REQUEST);
        }
        return text;
    }

    private byte[] read(HttpServletRequest request) throws IOException {
        int limit = store.limits().maxFileBytes();
        if (request.getContentLengthLong() > limit) {
            throw new ApiException(Problem.TOO_LARGE);
        }
        if (!uploads.tryAcquire()) {
            throw new ApiException(Problem.SERVICE_FULL);
        }
        try (InputStream in = request.getInputStream()) {
            Duration allowed = settings.uploads().timeLimit();
            long deadline = System.nanoTime() + allowed.toNanos();
            ByteArrayOutputStream content =
                    new ByteArrayOutputStream(Math.max(8192, (int) request.getContentLengthLong()));
            byte[] buffer = new byte[64 * 1024];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                content.write(buffer, 0, n);
                if (content.size() > limit) {
                    throw new ApiException(Problem.TOO_LARGE);
                }
                if (System.nanoTime() > deadline) {
                    throw new ApiException(Problem.UPLOAD_TOO_SLOW);
                }
            }
            return content.toByteArray();
        } finally {
            uploads.release();
        }
    }

    /** Headers carry only ASCII, so the browser sends the name percent-encoded. It is used as a label, never a path. */
    private static String fileName(String header) {
        if (header == null || header.length() > 2000) {
            return "";
        }
        try {
            return URLDecoder.decode(header.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }
}
