package com.thefineprint.build;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BoundaryPolicyTest {

    @Test
    void recognisesLabProjectPaths() {
        assertThat(BoundaryPolicy.isLabProject(":lab")).isTrue();
        assertThat(BoundaryPolicy.isLabProject(":lab:lab-algorithms")).isTrue();
        assertThat(BoundaryPolicy.isLabProject(":lab-demo")).isTrue();
        assertThat(BoundaryPolicy.isLabProject(":platform:app")).isFalse();
        assertThat(BoundaryPolicy.isLabProject(":platform:social")).isFalse();
        assertThat(BoundaryPolicy.isLabProject(":core-api")).isFalse();
    }

    @Test
    void recognisesLabExternalModules() {
        assertThat(BoundaryPolicy.isLabModule("com.thefineprint.lab", "anything")).isTrue();
        assertThat(BoundaryPolicy.isLabModule("com.thefineprint.lab.bench", "x")).isTrue();
        assertThat(BoundaryPolicy.isLabModule("org.example", "lab-algorithms")).isTrue();
        assertThat(BoundaryPolicy.isLabModule("com.thefineprint.labo", "x")).isFalse();
        assertThat(BoundaryPolicy.isLabModule("org.springframework", "spring-core")).isFalse();
    }

    @Test
    void resolvesDomainOfProjectPath() {
        assertThat(BoundaryPolicy.domainOf(":platform:domains:lending")).contains(":platform:domains:lending");
        assertThat(BoundaryPolicy.domainOf(":platform:domains:lending:fixtures"))
                .contains(":platform:domains:lending");
        assertThat(BoundaryPolicy.domainOf(":platform:domains:")).isEmpty();
        assertThat(BoundaryPolicy.domainOf(":platform:documents")).isEmpty();
    }

    @Test
    void forbidsCrossDomainButAllowsSameDomainAndSharedModules() {
        assertThat(BoundaryPolicy.projectViolation(":platform:domains:lending", ":platform:domains:insurance"))
                .isPresent();
        assertThat(BoundaryPolicy.projectViolation(":platform:domains:lending", ":platform:domains:lending:x"))
                .isEmpty();
        assertThat(BoundaryPolicy.projectViolation(":platform:domains:lending", ":core-api")).isEmpty();
        assertThat(BoundaryPolicy.projectViolation(":platform:app", ":platform:domains:lending")).isEmpty();
    }

    @Test
    void forbidsLabFromEveryOwner() {
        assertThat(BoundaryPolicy.projectViolation(":platform:app", ":lab:lab-demo")).isPresent();
        assertThat(BoundaryPolicy.projectViolation(":core-api", ":lab:lab-algorithms")).isPresent();
        assertThat(BoundaryPolicy.moduleViolation(":platform:app", "com.thefineprint.lab", "lab-algorithms", "1"))
                .isPresent();
        assertThat(BoundaryPolicy.moduleViolation(":platform:app", "org.junit", "junit-bom", "6")).isEmpty();
    }

    @Test
    void nothingMayDependOnTheDocumentWorker() {
        assertThat(BoundaryPolicy.projectViolation(":platform:app", ":doc-worker")).isPresent();
        assertThat(BoundaryPolicy.projectViolation(":platform:workerbroker", ":doc-worker")).isPresent();
        assertThat(BoundaryPolicy.projectViolation(":doc-worker", ":doc-worker")).isEmpty();
        assertThat(BoundaryPolicy.projectViolation(":platform:app", ":platform:workerbroker")).isEmpty();
    }
}
