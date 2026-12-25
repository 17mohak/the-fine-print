/**
 * <b>modelgateway</b>: the only path to an external language model. It limits what is sent, removes obvious personal
 * identifiers, and accepts only answers of an exact shape.
 *
 * <p>Must not: be called without the reader's consent for that document, log prompts or answers, or treat anything a
 * model returns as established. Quotations are verified by {@code provenance} afterwards.
 */
package com.thefineprint.platform.modelgateway;
