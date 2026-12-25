/**
 * <b>workerbroker</b>: starts the document worker, one process per job, and validates what it returns.
 *
 * <p>Must not: trust worker results, or parse file content itself (ARCHITECTURE_OVERVIEW section 4, ADR-0011).
 */
package com.thefineprint.platform.workerbroker;
