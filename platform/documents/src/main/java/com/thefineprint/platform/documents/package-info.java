/**
 * <b>documents</b>: upload checks and the document store. Documents are held in memory only, belong to exactly one
 * workspace, expire, and are gone once removed (ADR-0011).
 *
 * <p>Must not: interpret file content beyond its signature and size, or write a document to disk.
 */
package com.thefineprint.platform.documents;
