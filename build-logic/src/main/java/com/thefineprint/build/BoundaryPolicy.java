package com.thefineprint.build;

import java.util.Optional;

/**
 * Pure policy describing which dependencies are forbidden between modules.
 *
 * <p>Rules (IMPLEMENTATION_ROADMAP P0 acceptance; ARCHITECTURE_OVERVIEW section 2):
 * <ol>
 *   <li>No project outside {@code :lab} may resolve any {@code lab} project or {@code lab-*} artefact on any
 *       classpath. Lab code must never reach the platform runtime classpath.</li>
 *   <li>A domain module ({@code :platform:domains:*}) may not resolve another domain module, directly or
 *       transitively.</li>
 *   <li>No project may resolve {@code :doc-worker}. It parses untrusted files and runs only as a separate process
 *       (ADR-0011).</li>
 * </ol>
 */
public final class BoundaryPolicy {

    /** Reserved Maven group for any future lab artefacts. */
    public static final String LAB_GROUP = "com.thefineprint.lab";

    static final String WORKER_PATH = ":doc-worker";

    static final String DOMAINS_PREFIX = ":platform:domains:";

    private BoundaryPolicy() {
    }

    /** True if the Gradle project path is part of the isolated algorithm lab. */
    public static boolean isLabProject(String projectPath) {
        for (String segment : projectPath.split(":")) {
            if (isLabName(segment)) {
                return true;
            }
        }
        return false;
    }

    /** True if an external module coordinate belongs to the isolated algorithm lab. */
    public static boolean isLabModule(String group, String name) {
        return group.equals(LAB_GROUP) || group.startsWith(LAB_GROUP + ".") || isLabName(name);
    }

    /** Returns the domain-module path that contains {@code projectPath}, if any. */
    public static Optional<String> domainOf(String projectPath) {
        if (!projectPath.startsWith(DOMAINS_PREFIX)) {
            return Optional.empty();
        }
        String rest = projectPath.substring(DOMAINS_PREFIX.length());
        if (rest.isEmpty()) {
            return Optional.empty();
        }
        int next = rest.indexOf(':');
        return Optional.of(DOMAINS_PREFIX + (next < 0 ? rest : rest.substring(0, next)));
    }

    /**
     * Returns a violation message if {@code owner} may not depend on project {@code dependencyPath},
     * or empty if the dependency is allowed.
     */
    public static Optional<String> projectViolation(String owner, String dependencyPath) {
        if (isLabProject(dependencyPath)) {
            return Optional.of(owner + " resolves lab project " + dependencyPath
                    + " (platform must never depend on lab-*; D-19/D-22)");
        }
        if (dependencyPath.equals(WORKER_PATH) && !owner.equals(WORKER_PATH)) {
            return Optional.of(owner + " resolves " + WORKER_PATH
                    + " (the document worker runs only as a separate process; ADR-0011)");
        }
        Optional<String> ownerDomain = domainOf(owner);
        Optional<String> depDomain = domainOf(dependencyPath);
        if (ownerDomain.isPresent() && depDomain.isPresent() && !ownerDomain.equals(depDomain)) {
            return Optional.of(owner + " resolves another domain module " + dependencyPath
                    + " (domain modules must not depend on each other)");
        }
        return Optional.empty();
    }

    /** Returns a violation message if {@code owner} may not depend on the external module, else empty. */
    public static Optional<String> moduleViolation(String owner, String group, String name, String version) {
        if (isLabModule(group, name)) {
            return Optional.of(owner + " resolves lab artefact " + group + ":" + name + ":" + version
                    + " (platform must never depend on lab-*; D-19/D-22)");
        }
        return Optional.empty();
    }

    private static boolean isLabName(String name) {
        return name.equals("lab") || name.startsWith("lab-");
    }
}
