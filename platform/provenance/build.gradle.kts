// Evidence: decides whether a quotation is really in the document, and where (SYSTEM_DESIGN 5).
plugins {
    id("fineprint.java-conventions")
}

dependencies {
    api(project(":core-api"))
    api(project(":platform:canonical"))
}
