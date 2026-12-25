package com.thefineprint.platform.workerbroker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.document.TextSource;
import com.thefineprint.platform.workerbroker.WorkerException.Reason;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Starts real worker processes. */
class DocumentWorkerTest {

    private static final WorkerSettings.Ocr NO_OCR = new WorkerSettings.Ocr("", "eng", 0, Duration.ZERO);

    private static WorkerSettings settings(int heap, Duration timeout) {
        return new WorkerSettings(Path.of(System.getProperty("fineprint.worker.lib")), WorkerSettings.currentJava(),
                heap, 2, Duration.ofSeconds(20), timeout, timeout, 200, 2_000_000, NO_OCR);
    }

    private final DocumentWorker worker = new DocumentWorker(settings(256, Duration.ofSeconds(40)));

    private static byte[] sample(String name) throws IOException {
        return Files.readAllBytes(Path.of(System.getProperty("fineprint.samples"), name));
    }

    private static void assertFails(ThrowingCallable call, Reason reason) {
        assertThatThrownBy(call).isInstanceOfSatisfying(WorkerException.class,
                e -> assertThat(e.reason()).isEqualTo(reason));
    }

    @Test
    void readsARealPolicyWithPositions() throws Exception {
        ExtractedDocument document = worker.extract(sample("health-policy.pdf"), new JobHandle());
        assertThat(document.pages()).hasSizeGreaterThan(3).allMatch(p -> p.source() == TextSource.TEXT_LAYER);
        assertThat(document.pages().getFirst().words()).anySatisfy(w -> {
            assertThat(w.text()).isEqualTo("Aarogya");
            assertThat(w.x1()).isGreaterThan(w.x0());
            assertThat(w.y0()).isBetween(0f, 200f);
        });
    }

    @ParameterizedTest
    @CsvSource({"encrypted.pdf,ENCRYPTED", "damaged.pdf,MALFORMED"})
    void passesOnTheReasonForAFailure(String file, Reason reason) {
        assertFails(() -> worker.extract(sample(file), new JobHandle()), reason);
        assertFails(() -> worker.render(sample(file), 1, 1, 72), reason);
    }

    @Test
    void returnsPageImages() throws Exception {
        assertThat(worker.render(sample("health-policy.pdf"), 1, 2, 60)).containsOnlyKeys(1, 2);
        assertFails(() -> worker.render(sample("health-policy.pdf"), 90, 90, 60), Reason.INTERNAL);
    }

    @Test
    void stopsAWorkerThatRunsTooLong() {
        DocumentWorker impatient = new DocumentWorker(settings(256, Duration.ofMillis(50)));
        assertFails(() -> impatient.extract(sample("health-policy.pdf"), new JobHandle()), Reason.RESOURCE_LIMIT);
    }

    @Test
    void stopsAWorkerThatNeedsTooMuchMemory() {
        DocumentWorker small = new DocumentWorker(settings(8, Duration.ofSeconds(40)));
        assertFails(() -> small.render(sample("health-policy.pdf"), 1, 5, 200), Reason.RESOURCE_LIMIT);
    }

    @Test
    void cancellingStopsTheJob() throws Exception {
        JobHandle before = new JobHandle();
        before.cancel();
        assertFails(() -> worker.extract(sample("health-policy.pdf"), before), Reason.CANCELLED);

        JobHandle during = new JobHandle();
        byte[] pdf = sample("health-policy.pdf");
        CompletableFuture<ExtractedDocument> job = CompletableFuture.supplyAsync(() -> {
            try {
                return worker.extract(pdf, during);
            } catch (WorkerException e) {
                throw new IllegalStateException(e.reason().name());
            }
        });
        Thread.sleep(150);
        during.cancel();
        assertThatThrownBy(job::get).isInstanceOf(ExecutionException.class).hasMessageContaining("CANCELLED");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "not json",
        "{\"type\":\"document\",\"pages\":1}\n{\"type\":\"end\"}",
        // cut short: no end marker
        "{\"type\":\"document\",\"pages\":1}\n{\"type\":\"page\",\"number\":1,\"width\":10,\"height\":10,"
            + "\"source\":\"NONE\",\"images\":false,\"words\":[]}",
        // wrong page number
        "{\"type\":\"document\",\"pages\":1}\n{\"type\":\"page\",\"number\":7,\"width\":10,\"height\":10,"
            + "\"source\":\"NONE\",\"images\":false,\"words\":[]}\n{\"type\":\"end\"}",
        // unknown source
        "{\"type\":\"document\",\"pages\":1}\n{\"type\":\"page\",\"number\":1,\"width\":10,\"height\":10,"
            + "\"source\":\"GUESS\",\"images\":false,\"words\":[]}\n{\"type\":\"end\"}",
        // incomplete word
        "{\"type\":\"document\",\"pages\":1}\n{\"type\":\"page\",\"number\":1,\"width\":10,\"height\":10,"
            + "\"source\":\"OCR\",\"images\":true,\"words\":[[\"a\",1]]}\n{\"type\":\"end\"}"})
    void refusesAResultThatIsNotWellFormed(String output) {
        assertFails(() -> worker.parse(output), Reason.INTERNAL);
    }
}
