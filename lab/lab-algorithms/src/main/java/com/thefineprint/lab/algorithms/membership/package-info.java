/**
 * A2 — probabilistic membership screening: a Bloom filter with its own seeded 64-bit hash and
 * double hashing. Algorithm code (see docs/adr/0010); never a production dependency. A positive answer means
 * "possibly present" and must always be confirmed exactly. Explained in {@code docs/lab/A2_BLOOM_FILTER.md}.
 */
package com.thefineprint.lab.algorithms.membership;
