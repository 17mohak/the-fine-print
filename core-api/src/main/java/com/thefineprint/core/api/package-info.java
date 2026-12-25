/**
 * THE FINE PRINT shared API: service-provider interfaces (SPIs) and data-transfer types used by both the
 * platform and the isolated algorithm lab.
 *
 * <p><b>Rules (ARCHITECTURE_OVERVIEW section 2, section 5; D-21):</b>
 * <ul>
 *   <li>This module contains interfaces, value types, and small text helpers without state. Product logic belongs to the
 *       platform modules.</li>
 *   <li>It depends only on {@code java.*} (enforced by ArchUnit in {@code :architecture-tests}).</li>
 *   <li>Implementations live elsewhere: the product's in {@code platform}, the project's own algorithms in
 *       {@code lab}. The platform never uses the lab.</li>
 * </ul>
 */
package com.thefineprint.core.api;
