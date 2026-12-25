package com.thefineprint.platform.app;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.platform.canonical.CanonicalDocument;
import com.thefineprint.platform.canonical.Canonicaliser;
import com.thefineprint.platform.documents.DocumentStore;
import com.thefineprint.platform.documents.StoredDocument;
import com.thefineprint.platform.documents.StoredDocument.Stage;
import com.thefineprint.platform.understand.DocumentAnalyser;
import com.thefineprint.platform.workerbroker.DocumentWorker;
import com.thefineprint.platform.workerbroker.JobHandle;
import com.thefineprint.platform.workerbroker.WorkerException;
import com.thefineprint.platform.workerbroker.WorkerException.Reason;
import jakarta.annotation.PreDestroy;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Takes an uploaded document through reading, structuring and checking, and erases what has expired. */
@Component
class DocumentProcessor {

    private static final Logger LOG = LoggerFactory.getLogger(DocumentProcessor.class);
    private static final int IMAGE_BATCH = 4;
    /** Words, positions, clauses and findings took 21 bytes for each character of the sample policy; doubled here. */
    private static final long BYTES_PER_CHARACTER = 42;

    private final DocumentWorker worker;
    private final DocumentAnalyser analyser;
    private final DocumentStore<ProcessedDocument> store;
    private final int pageImageDpi;
    private final ThreadPoolExecutor jobs;

    DocumentProcessor(DocumentWorker worker, DocumentAnalyser analyser, DocumentStore<ProcessedDocument> store,
            ServiceSettings settings) {
        this.worker = worker;
        this.analyser = analyser;
        this.store = store;
        this.pageImageDpi = settings.worker().pageImageDpi();
        int threads = settings.worker().concurrency();
        this.jobs = new ThreadPoolExecutor(threads, threads, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(settings.worker().queue()), Thread.ofPlatform().name("document-", 1).factory());
    }

    /** Queues the document. Returns false when too many are already waiting. */
    boolean submit(StoredDocument<ProcessedDocument> document) {
        JobHandle handle = new JobHandle();
        document.onRemoval(handle::cancel);
        String request = MDC.get(RequestGuard.REQUEST_ID);
        try {
            jobs.execute(() -> {
                MDC.put(RequestGuard.REQUEST_ID, request);
                try {
                    process(document, handle);
                } finally {
                    MDC.clear();
                }
            });
            return true;
        } catch (RejectedExecutionException e) {
            return false;
        }
    }

    private void process(StoredDocument<ProcessedDocument> document, JobHandle handle) {
        if (document.removed()) {
            return;
        }
        long started = System.nanoTime();
        try {
            document.advance(Stage.READING);
            ExtractedDocument extracted = worker.extract(document.original(), handle);
            document.advance(Stage.STRUCTURING);
            CanonicalDocument canonical = Canonicaliser.canonicalise(extracted);
            document.advance(Stage.CHECKING);
            store.complete(document, new ProcessedDocument(analyser.analyse(canonical), Optional.empty()),
                    canonical.length() * BYTES_PER_CHARACTER);
            LOG.info("document ready pages={} characters={} milliseconds={}", extracted.pages().size(),
                    canonical.length(), (System.nanoTime() - started) / 1_000_000);
        } catch (WorkerException e) {
            document.fail(e.reason().name());
            if (e.reason() == Reason.INTERNAL) {
                LOG.error("document worker failed");
            } else {
                LOG.info("document not readable reason={}", e.reason());
            }
        } catch (RuntimeException | StackOverflowError e) {
            // Only the type is logged: a message may quote the document.
            document.fail(Reason.INTERNAL.name());
            LOG.error("document processing failed type={} at={}", e.getClass().getName(),
                    e.getStackTrace().length == 0 ? "unknown" : e.getStackTrace()[0]);
        }
    }

    /** A picture of one page. Neighbouring pages are drawn at the same time, because they are usually wanted next. */
    byte[] pageImage(StoredDocument<ProcessedDocument> document, int page, int pageCount) throws WorkerException {
        Optional<byte[]> known = document.pageImage(page);
        if (known.isPresent()) {
            return known.get();
        }
        synchronized (document.drawingLock()) {
            known = document.pageImage(page);
            if (known.isPresent()) {
                return known.get();
            }
            int from = (page - 1) / IMAGE_BATCH * IMAGE_BATCH + 1;
            int to = Math.min(from + IMAGE_BATCH - 1, pageCount);
            var images = worker.render(document.original(), from, to, pageImageDpi);
            document.keepPageImages(images);
            return images.get(page);
        }
    }

    @Scheduled(fixedDelayString = "PT1M")
    void eraseExpired() {
        int erased = store.removeExpired();
        if (erased > 0) {
            LOG.info("expired workspaces erased count={}", erased);
        }
    }

    @PreDestroy
    void stop() {
        jobs.shutdownNow();
    }
}
