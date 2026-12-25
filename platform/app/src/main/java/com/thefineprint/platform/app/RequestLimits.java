package com.thefineprint.platform.app;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** Counts requests per visitor address in fixed windows. Addresses are kept in memory only, for one window. */
final class RequestLimits {

    private static final int MAX_ADDRESSES = 50_000;

    private final Clock clock;
    private final long windowMillis;
    private final int allowed;
    private final Map<String, Integer> counts = new HashMap<>();
    private long window;

    RequestLimits(Clock clock, Duration window, int allowed) {
        this.clock = clock;
        this.windowMillis = window.toMillis();
        this.allowed = allowed;
    }

    synchronized boolean permit(String address) {
        long current = clock.millis() / windowMillis;
        if (current != window || counts.size() >= MAX_ADDRESSES) {
            window = current;
            counts.clear();
        }
        return counts.merge(network(address), 1, Integer::sum) <= allowed;
    }

    /** One IPv6 customer usually has a whole /64, so the first four groups identify the visitor. */
    static String network(String address) {
        if (address.indexOf(':') < 0) {
            return address;
        }
        String[] groups = address.split(":", -1);
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i < Math.min(4, groups.length); i++) {
            prefix.append(groups[i]).append(':');
        }
        return prefix.toString();
    }
}
