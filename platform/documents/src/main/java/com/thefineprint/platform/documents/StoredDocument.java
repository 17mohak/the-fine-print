package com.thefineprint.platform.documents;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * One uploaded document and everything derived from it. All of it lives in this object and disappears with it.
 *
 * @param <R> what processing produces
 */
public final class StoredDocument<R> {

    /** Where processing has got to. */
    public enum Stage {
        /** Accepted and waiting for a free worker. */
        RECEIVED,
        READING,
        STRUCTURING,
        CHECKING,
        READY,
        FAILED
    }

    private static final long MAX_IMAGE_BYTES = 24L * 1024 * 1024;

    private final String id;
    private final String fileName;
    private final Instant receivedAt;
    private final String fingerprint;
    private final byte[] original;
    private final Map<Integer, byte[]> pageImages = new LinkedHashMap<>(16, 0.75f, true);
    private final Object drawing = new Object();
    private long imageBytes;
    private long derivedBytes;
    private Stage stage = Stage.RECEIVED;
    private String failure = "";
    private R result;
    private Runnable onRemoval = () -> { };
    private boolean removed;

    StoredDocument(String id, String fileName, byte[] original, Instant receivedAt) {
        this.id = id;
        this.fileName = fileName;
        this.original = original;
        this.receivedAt = receivedAt;
        this.fingerprint = sha256(original);
    }

    public String id() {
        return id;
    }

    /** The name the visitor's file had. For display only; never used as a path. */
    public String fileName() {
        return fileName;
    }

    public Instant receivedAt() {
        return receivedAt;
    }

    /** SHA-256 of the file, so that a report can say exactly which file it describes. */
    public String fingerprint() {
        return fingerprint;
    }

    public int size() {
        return original.length;
    }

    /** The uploaded bytes. Handed only to the document worker. */
    public byte[] original() {
        return original;
    }

    public synchronized Stage stage() {
        return stage;
    }

    public synchronized String failure() {
        return failure;
    }

    public synchronized Optional<R> result() {
        return Optional.ofNullable(result);
    }

    public synchronized void advance(Stage next) {
        if (stage != Stage.FAILED && stage != Stage.READY) {
            stage = next;
        }
    }

    /** Called through the store, which first checks that there is room for the result. */
    synchronized void complete(R outcome, long estimatedBytes) {
        if (!removed) {
            result = outcome;
            derivedBytes = estimatedBytes;
            stage = Stage.READY;
        }
    }

    /** Everything held for this document: the file, page pictures and an estimate for what was derived from it. */
    synchronized long heldBytes() {
        return removed ? 0 : original.length + imageBytes + derivedBytes;
    }

    /** Replaces the result of a document that is ready, for example after an additional analysis. */
    public synchronized void replaceResult(R outcome) {
        if (!removed && stage == Stage.READY) {
            result = outcome;
        }
    }

    public synchronized void fail(String reason) {
        stage = Stage.FAILED;
        failure = reason;
    }

    /** Registers what must stop when the document is removed. Runs at once if it already has been. */
    public synchronized void onRemoval(Runnable action) {
        onRemoval = action;
        if (removed) {
            action.run();
        }
    }

    public synchronized boolean removed() {
        return removed;
    }

    /** Held while pages are drawn, so that requests for the same document do not draw them twice. */
    public Object drawingLock() {
        return drawing;
    }

    public synchronized Optional<byte[]> pageImage(int page) {
        return Optional.ofNullable(pageImages.get(page));
    }

    public synchronized void keepPageImages(Map<Integer, byte[]> images) {
        if (removed) {
            return;
        }
        images.forEach((page, image) -> {
            byte[] replaced = pageImages.put(page, image);
            imageBytes += image.length - (replaced == null ? 0 : replaced.length);
        });
        var oldest = pageImages.values().iterator();
        while (imageBytes > MAX_IMAGE_BYTES && oldest.hasNext()) {
            imageBytes -= oldest.next().length;
            oldest.remove();
        }
    }

    /** Overwrites the file and drops everything derived from it. */
    synchronized void erase() {
        removed = true;
        onRemoval.run();
        Arrays.fill(original, (byte) 0);
        pageImages.clear();
        imageBytes = 0;
        derivedBytes = 0;
        result = null;
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every Java runtime provides SHA-256", e);
        }
    }
}
