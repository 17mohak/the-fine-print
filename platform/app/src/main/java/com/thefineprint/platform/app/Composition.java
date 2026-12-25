package com.thefineprint.platform.app;

import com.thefineprint.platform.documents.DocumentStore;
import com.thefineprint.platform.documents.StoreLimits;
import com.thefineprint.platform.domains.insurance.HealthInsuranceAnalyser;
import com.thefineprint.platform.identityaccess.WorkspaceTokens;
import com.thefineprint.platform.modelgateway.ChatCompletionsProvider;
import com.thefineprint.platform.modelgateway.ClauseReview;
import com.thefineprint.platform.provenance.EvidenceVerifier;
import com.thefineprint.platform.provenance.ExactQuoteVerifier;
import com.thefineprint.platform.understand.DocumentAnalyser;
import com.thefineprint.platform.workerbroker.DocumentWorker;
import com.thefineprint.platform.workerbroker.WorkerSettings;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Builds the platform's objects from the settings. */
@Configuration(proxyBeanMethods = false)
class Composition {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    WorkspaceTokens workspaceTokens() {
        return new WorkspaceTokens();
    }

    @Bean
    DocumentStore<ProcessedDocument> documentStore(ServiceSettings settings, Clock clock) {
        ServiceSettings.Workspaces w = settings.workspaces();
        return new DocumentStore<>(new StoreLimits(Math.toIntExact(settings.uploads().maxFileSize().toBytes()),
                w.maxDocuments(), w.maxTotalSize().toBytes(), w.idleTime(), w.maximumTime()), clock);
    }

    @Bean
    DocumentWorker documentWorker(ServiceSettings settings) {
        ServiceSettings.Worker w = settings.worker();
        ServiceSettings.Ocr ocr = settings.ocr();
        return new DocumentWorker(new WorkerSettings(Path.of(w.libraries()), WorkerSettings.currentJava(),
                w.heapMegabytes(), w.concurrency(), Duration.ofSeconds(20), w.extractTimeout(), w.renderTimeout(),
                settings.uploads().maxPages(), settings.uploads().maxCharacters(),
                new WorkerSettings.Ocr(ocr.executable(), ocr.languages(), ocr.maxPages(), ocr.timeLimit())));
    }

    @Bean
    EvidenceVerifier evidenceVerifier() {
        return new EvidenceVerifier(new ExactQuoteVerifier());
    }

    @Bean
    DocumentAnalyser documentAnalyser(EvidenceVerifier verifier) {
        return new DocumentAnalyser(List.of(new HealthInsuranceAnalyser()), verifier);
    }

    /** The optional model review; empty unless an operator configured a provider. */
    @Bean
    ModelReview modelReview(ServiceSettings settings) {
        ServiceSettings.Model m = settings.model();
        return new ModelReview(!m.configured() ? Optional.empty()
                : Optional.of(new ClauseReview(new ChatCompletionsProvider(new ChatCompletionsProvider.Settings(
                        m.provider(), m.address(), m.apiKey(), m.name(), m.timeout(), m.maxOutputTokens())),
                        m.maxDocumentCharacters())));
    }

    /** Holds the optional reviewer, because Spring treats an {@code Optional} bean specially. */
    record ModelReview(Optional<ClauseReview> reviewer) {
    }

    /** Without the worker no document can be read, so the service must not receive traffic. */
    @Bean
    HealthIndicator documentWorkerHealthIndicator(DocumentWorker worker) {
        return () -> worker.installed() ? Health.up().build() : Health.down().build();
    }
}
