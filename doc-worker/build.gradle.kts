// Sandboxed document worker (ADR-0011): a separate program that the platform starts once per job and then discards.
// It is the only place that parses untrusted PDF bytes. No platform module may depend on it (verifyBoundaries).
plugins {
    id("fineprint.java-conventions")
    application
}

application {
    mainClass = "com.thefineprint.docworker.Main"
}

dependencies {
    implementation(libs.pdfbox)
}

tasks.test {
    systemProperty("fineprint.samples", rootDir.resolve("data/samples/documents").path)
}

// Rewrites the sample files that are derived from the printed ones (see data/samples/documents/README.md).
tasks.register<JavaExec>("writeSamples") {
    description = "Regenerates the derived sample PDFs."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "com.thefineprint.docworker.SampleWriter"
    args(rootDir.resolve("data/samples/documents").path)
}
