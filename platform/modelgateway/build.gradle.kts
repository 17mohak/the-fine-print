// The only way to an external language model: optional, off by default, and never without the reader's consent.
plugins {
    id("fineprint.java-conventions")
}

dependencies {
    api(project(":core-api"))
    implementation(platform(libs.spring.boot.dependencies))
    implementation(libs.jackson.databind)
}
