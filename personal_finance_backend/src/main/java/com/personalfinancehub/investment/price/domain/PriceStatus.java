package com.personalfinancehub.investment.price.domain;

/**
 * Where a holding's current price and value came from.
 */
public enum PriceStatus {
    /** Priced from a provider quote that is within the cache lifetime. */
    QUOTED,
    /** The latest lookup failed; priced from the last good quote, which is older. */
    STALE,
    /** No quote could be fetched; the snapshot's market value is shown instead. */
    UNAVAILABLE,
    /** Live prices were not requested or not supported; values are from the snapshot. */
    SNAPSHOT
}
