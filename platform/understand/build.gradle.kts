// Turns canonical text into clauses, definitions, references and values, and runs every proposed finding through the
// evidence gate (SYSTEM_DESIGN 2.5, 3, 5).
plugins {
    id("fineprint.java-conventions")
}

dependencies {
    api(project(":core-api"))
    api(project(":platform:canonical"))
    api(project(":platform:provenance"))
}
