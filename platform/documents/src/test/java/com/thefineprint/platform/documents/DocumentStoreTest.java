package com.thefineprint.platform.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.thefineprint.platform.documents.StoredDocument.Stage;
import com.thefineprint.platform.documents.UploadRejected.Reason;
import com.thefineprint.platform.identityaccess.WorkspaceId;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DocumentStoreTest {

    private static final WorkspaceId ASHA = new WorkspaceId("asha");
    private static final WorkspaceId RAVI = new WorkspaceId("ravi");

    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-25T06:00:00Z");

        void pass(Duration time) {
            now = now.plus(time);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final TestClock clock = new TestClock();
    private final DocumentStore<String> store = new DocumentStore<>(
            new StoreLimits(100, 2, 150, Duration.ofMinutes(30), Duration.ofHours(2)), clock);

    private static byte[] pdf(int size) {
        byte[] content = new byte[size];
        System.arraycopy("%PDF-1.7".getBytes(StandardCharsets.US_ASCII), 0, content, 0, 8);
        return content;
    }

    private StoredDocument<String> upload(WorkspaceId owner) throws UploadRejected {
        return store.add(owner, "policy.pdf", pdf(40));
    }

    private void assertRejected(byte[] content, Reason reason) {
        assertThatThrownBy(() -> store.add(ASHA, "x.pdf", content))
                .isInstanceOfSatisfying(UploadRejected.class, e -> assertThat(e.reason()).isEqualTo(reason));
    }

    @Test
    void refusesFilesByContentNotByName() {
        assertRejected(new byte[0], Reason.EMPTY);
        assertRejected(pdf(101), Reason.TOO_LARGE);
        assertRejected("<html>hello</html>".getBytes(StandardCharsets.US_ASCII), Reason.NOT_A_PDF);
        assertRejected("%PD".getBytes(StandardCharsets.US_ASCII), Reason.NOT_A_PDF);
    }

    @Test
    void limitsAWorkspaceAndTheWholeService() throws UploadRejected {
        upload(ASHA);
        upload(ASHA);
        assertRejected(pdf(40), Reason.WORKSPACE_FULL);
        upload(RAVI);
        assertThatThrownBy(() -> upload(RAVI)).hasMessage("SERVICE_FULL");
        store.removeAll(ASHA);
        upload(RAVI);
        assertThat(store.bytesHeld()).isEqualTo(80);
    }

    @Test
    void oneWorkspaceCannotReachAnother() throws UploadRejected {
        String id = upload(ASHA).id();
        assertThat(store.find(ASHA, id)).isPresent();
        assertThat(store.find(RAVI, id)).isEmpty();
        assertThat(store.list(RAVI)).isEmpty();
        assertThat(store.remove(RAVI, id)).isFalse();
        store.removeAll(RAVI);
        assertThat(store.find(ASHA, id)).isPresent();
    }

    @Test
    void removalErasesTheContentAndStopsTheJob() throws UploadRejected {
        StoredDocument<String> document = upload(ASHA);
        AtomicInteger stopped = new AtomicInteger();
        document.onRemoval(stopped::incrementAndGet);
        store.complete(document, "derived text", 0);
        document.keepPageImages(Map.of(1, new byte[10]));

        assertThat(store.remove(ASHA, document.id())).isTrue();

        assertThat(store.find(ASHA, document.id())).isEmpty();
        assertThat(document.original()).containsOnly(0);
        assertThat(document.result()).isEmpty();
        assertThat(document.pageImage(1)).isEmpty();
        assertThat(stopped).hasValue(1);
        assertThat(store.bytesHeld()).isZero();
        store.complete(document, "late result", 0);
        document.keepPageImages(Map.of(1, new byte[10]));
        assertThat(document.result()).isEmpty();
        assertThat(document.pageImage(1)).isEmpty();
    }

    @Test
    void expiresWhenIdleEvenBeforeTheTimerRuns() throws UploadRejected {
        StoredDocument<String> document = upload(ASHA);
        clock.pass(Duration.ofMinutes(29));
        assertThat(store.find(ASHA, document.id())).isPresent(); // counts as use
        clock.pass(Duration.ofMinutes(29));
        assertThat(store.find(ASHA, document.id())).isPresent();
        clock.pass(Duration.ofMinutes(30));
        assertThat(store.find(ASHA, document.id())).isEmpty();
        assertThat(document.original()).containsOnly(0);
    }

    @Test
    void expiresAtTheLatestAfterTheMaximumTime() throws UploadRejected {
        String id = upload(ASHA).id();
        for (int i = 0; i < 5; i++) {
            clock.pass(Duration.ofMinutes(20));
            assertThat(store.find(ASHA, id)).isPresent();
        }
        clock.pass(Duration.ofMinutes(20));
        assertThat(store.find(ASHA, id)).isEmpty();
    }

    @Test
    void theTimerErasesWhatNobodyAsksForAgain() throws UploadRejected {
        StoredDocument<String> document = upload(ASHA);
        clock.pass(Duration.ofMinutes(31));
        assertThat(store.removeExpired()).isEqualTo(1);
        assertThat(document.removed()).isTrue();
        assertThat(store.documentCount()).isZero();
    }

    @Test
    void aFinishedDocumentDoesNotGoBackToAnEarlierStage() throws UploadRejected {
        StoredDocument<String> document = upload(ASHA);
        document.fail("ENCRYPTED");
        document.advance(Stage.CHECKING);
        assertThat(document.stage()).isEqualTo(Stage.FAILED);
    }

    @ParameterizedTest
    @CsvSource({"../../etc/passwd,passwd", "C:\\Users\\a\\policy.pdf,policy.pdf", "'  ',document.pdf",
        "पॉलिसी.pdf,पॉलिसी.pdf"})
    void theFileNameIsOnlyALabel(String given, String shown) throws UploadRejected {
        assertThat(store.add(ASHA, given, pdf(10)).fileName()).isEqualTo(shown);
    }

    @Test
    void askingAboutTheWorkspaceDoesNotKeepItAlive() throws UploadRejected {
        StoredDocument<String> document = upload(ASHA);
        clock.pass(Duration.ofMinutes(20));
        assertThat(store.list(ASHA)).hasSize(1);
        assertThat(store.expiry(ASHA)).isPresent();
        clock.pass(Duration.ofMinutes(11));
        assertThat(store.find(ASHA, document.id())).isEmpty();
    }

    @Test
    void whatIsDerivedCountsTowardsTheLimit() throws UploadRejected {
        StoredDocument<String> first = upload(ASHA);
        store.complete(first, "findings", 60);
        first.keepPageImages(Map.of(1, new byte[10]));
        assertThat(store.bytesHeld()).isEqualTo(110);
        StoredDocument<String> second = upload(RAVI);
        store.complete(second, "findings", 60);
        assertThat(second.failure()).isEqualTo("SERVICE_FULL");
        assertThat(second.result()).isEmpty();
        store.removeAll(ASHA);
        assertThat(store.bytesHeld()).isEqualTo(40);
    }
}
