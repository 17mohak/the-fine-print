/**
 * <b>canonical</b>: turns the worker's words into one normalised reading text, and keeps the way back from every
 * character to the page and word it came from (SYSTEM_DESIGN section 2, layer L1).
 *
 * <p>Must not: change the worker's words, or accept unvalidated worker output.
 */
package com.thefineprint.platform.canonical;
