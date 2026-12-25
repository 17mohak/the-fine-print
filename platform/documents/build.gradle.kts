// Upload checks and the in-memory document store with its expiry and deletion rules (ADR-0011).
plugins {
    id("fineprint.java-conventions")
}

dependencies {
    api(project(":core-api"))
    api(project(":platform:identity-access"))
}
