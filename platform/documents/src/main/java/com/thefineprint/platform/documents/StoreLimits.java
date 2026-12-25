package com.thefineprint.platform.documents;

import java.time.Duration;

/**
 * How much is kept, and for how long.
 *
 * @param idleTime a workspace is erased this long after it was last used
 * @param maximumTime a workspace is erased this long after its first document, used or not
 */
public record StoreLimits(int maxFileBytes, int maxDocumentsPerWorkspace, long maxTotalBytes, Duration idleTime,
        Duration maximumTime) {
}
