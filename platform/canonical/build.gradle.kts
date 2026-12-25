// Canonical text: turns the worker's words into one normalised text with exact links back to pages (SYSTEM_DESIGN 2).
plugins {
    id("fineprint.java-conventions")
}

dependencies {
    api(project(":core-api"))
    implementation(libs.icu4j)
}
