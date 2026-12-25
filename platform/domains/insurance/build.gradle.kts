// Interprets Indian health-insurance policy wording written in English (SYSTEM_DESIGN 8).
plugins {
    id("fineprint.java-conventions")
}

dependencies {
    api(project(":core-api"))
}

dependencies {
    // Tests run the rules through the real structure and evidence checks.
    testImplementation(project(":platform:understand"))
}
