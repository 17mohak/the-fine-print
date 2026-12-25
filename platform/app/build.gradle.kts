// Composition root: the web application, its API, and everything they are wired from.
plugins {
    id("fineprint.java-conventions")
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation(platform(libs.spring.boot.dependencies))
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.actuator)

    // Composition: the app's runtime classpath is "the platform runtime classpath" checked by verifyBoundaries.
    implementation(project(":core-api"))
    listOf(
        "identity-access", "crypto", "documents", "workerbroker", "canonical", "provenance", "knowledge",
        "understand", "modelgateway", "commitments", "cases", "integrations", "audit",
    ).forEach { implementation(project(":platform:$it")) }
    listOf("generic-agreement", "lending", "insurance", "tenancy", "subscriptions", "warranties")
        .forEach { implementation(project(":platform:domains:$it")) }

    testImplementation(platform(libs.spring.boot.dependencies))
    testImplementation(libs.spring.boot.starter.test)
}

// The web application is plain HTML, CSS and JavaScript modules; it is served as it is, without a build step.
tasks.processResources {
    from(rootDir.resolve("web")) {
        into("static")
        exclude("README.md", "package.json", "tests/**")
    }
    from(rootDir.resolve("data/samples/documents/health-policy.pdf")) {
        into("static/sample")
    }
}

// The document worker is a separate program. It is installed next to the application, never on its classpath.
val workerLibraries = project(":doc-worker").layout.buildDirectory.dir("install/doc-worker/lib")

tasks.test {
    dependsOn(":doc-worker:installDist")
    systemProperty("fineprint.worker.libraries", workerLibraries.get().asFile.path)
    systemProperty("fineprint.samples", rootDir.resolve("data/samples/documents").path)
    systemProperty("fineprint.hosting-headers", rootDir.resolve("ops/deploy/google/headers.json").path)
    systemProperty("fineprint.openapi", rootDir.resolve("api/openapi.yaml").path)
}

tasks.bootRun {
    dependsOn(":doc-worker:installDist")
    workingDir = rootDir
}
