package com.thefineprint.platform.identityaccess;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class WorkspaceTokensTest {

    private final WorkspaceTokens tokens = new WorkspaceTokens();

    @Test
    void everyTokenIsDifferentAndIdentifiesOneWorkspace() {
        assertThat(Stream.generate(tokens::issue).limit(1000).distinct()).hasSize(1000);
        String token = tokens.issue();
        assertThat(tokens.identify(token)).isPresent().isEqualTo(tokens.identify(token));
        assertThat(tokens.identify(token)).isNotEqualTo(tokens.identify(tokens.issue()));
    }

    @Test
    void theIdentifierRevealsNeitherTheTokenNorItself() {
        String token = tokens.issue();
        WorkspaceId id = tokens.identify(token).orElseThrow();
        assertThat(id.value()).doesNotContain(token);
        assertThat(id).hasToString("WorkspaceId[hidden]");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "short", "../../etc/passwd", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa!"})
    void refusesAnythingThatIsNotAToken(String value) {
        assertThat(tokens.identify(value)).isEmpty();
    }
}
