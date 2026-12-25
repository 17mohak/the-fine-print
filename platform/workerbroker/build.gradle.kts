// Starts the sandboxed document worker, limits it, and validates everything it returns (ADR-0011).
plugins {
    id("fineprint.java-conventions")
}

dependencies {
    api(project(":core-api"))
    implementation(platform(libs.spring.boot.dependencies))
    implementation(libs.jackson.databind)
}

// The worker is found through its installation folder, never through a classpath.
val workerLibraries = project(":doc-worker").layout.buildDirectory.dir("install/doc-worker/lib")
tasks.test {
    dependsOn(":doc-worker:installDist")
    systemProperty("fineprint.worker.lib", workerLibraries.get().asFile.path)
    systemProperty("fineprint.samples", rootDir.resolve("data/samples/documents").path)
}
