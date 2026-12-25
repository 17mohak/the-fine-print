package com.thefineprint.platform.documents;

import com.thefineprint.platform.documents.UploadRejected.Reason;
import com.thefineprint.platform.identityaccess.WorkspaceId;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Holds uploaded documents in memory, partitioned by workspace. A document can only be reached with the workspace it was
 * uploaded from; asking with any other gives the same answer as asking for one that does not exist.
 *
 * @param <R> what processing produces
 */
public final class DocumentStore<R> {

    private static final int SIGNATURE_WINDOW = 1024;
    private static final int MAX_NAME_LENGTH = 120;

    private static final class Workspace<R> {
        private final Map<String, StoredDocument<R>> documents = new LinkedHashMap<>();
        private final Instant openedAt;
        private Instant lastUsed;

        private Workspace(Instant now) {
            openedAt = now;
            lastUsed = now;
        }
    }

    private final Map<WorkspaceId, Workspace<R>> workspaces = new HashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final StoreLimits limits;
    private final Clock clock;

    public DocumentStore(StoreLimits limits, Clock clock) {
        this.limits = limits;
        this.clock = clock;
    }

    public StoreLimits limits() {
        return limits;
    }

    /** Accepts an upload after checking its size and its actual leading bytes. The declared type is ignored. */
    public synchronized StoredDocument<R> add(WorkspaceId owner, String fileName, byte[] content)
            throws UploadRejected {
        if (content.length == 0) {
            throw new UploadRejected(Reason.EMPTY);
        }
        if (content.length > limits.maxFileBytes()) {
            throw new UploadRejected(Reason.TOO_LARGE);
        }
        if (!looksLikePdf(content)) {
            throw new UploadRejected(Reason.NOT_A_PDF);
        }
        removeExpired();
        Workspace<R> workspace = workspaces.get(owner);
        if (workspace != null && workspace.documents.size() >= limits.maxDocumentsPerWorkspace()) {
            throw new UploadRejected(Reason.WORKSPACE_FULL);
        }
        if (bytesHeld() + content.length > limits.maxTotalBytes()) {
            throw new UploadRejected(Reason.SERVICE_FULL);
        }
        Instant now = clock.instant();
        if (workspace == null) {
            workspace = new Workspace<>(now);
            workspaces.put(owner, workspace);
        }
        workspace.lastUsed = now;
        StoredDocument<R> document = new StoredDocument<>(newId(), displayName(fileName), content, now);
        workspace.documents.put(document.id(), document);
        return document;
    }

    public synchronized Optional<StoredDocument<R>> find(WorkspaceId owner, String documentId) {
        Optional<StoredDocument<R>> document = live(owner).map(w -> w.documents.get(documentId));
        document.ifPresent(d -> workspaces.get(owner).lastUsed = clock.instant());
        return document;
    }

    public synchronized List<StoredDocument<R>> list(WorkspaceId owner) {
        return live(owner).map(w -> List.copyOf(w.documents.values())).orElse(List.of());
    }

    /**
     * When the workspace will be erased if it is not used again; empty when there is none. Asking does not count as use,
     * so a page left open in a forgotten tab does not keep a document alive.
     */
    public synchronized Optional<Instant> expiry(WorkspaceId owner) {
        return live(owner).map(this::expiry);
    }

    /**
     * Keeps what processing produced. When there is no room for it, the document fails with {@code SERVICE_FULL}.
     *
     * @param estimatedBytes about how much memory the result takes; a small PDF can hold a great deal of text
     */
    public synchronized void complete(StoredDocument<R> document, R result, long estimatedBytes) {
        if (bytesHeld() + estimatedBytes > limits.maxTotalBytes()) {
            document.fail(Reason.SERVICE_FULL.name());
        } else {
            document.complete(result, estimatedBytes);
        }
    }

    /** Erases one document. Returns false when this workspace has no such document. */
    public synchronized boolean remove(WorkspaceId owner, String documentId) {
        Optional<Workspace<R>> workspace = live(owner);
        StoredDocument<R> document = workspace.map(w -> w.documents.remove(documentId)).orElse(null);
        if (document == null) {
            return false;
        }
        document.erase();
        if (workspace.get().documents.isEmpty()) {
            workspaces.remove(owner);
        }
        return true;
    }

    /** Erases the workspace and everything in it. */
    public synchronized void removeAll(WorkspaceId owner) {
        Workspace<R> workspace = workspaces.remove(owner);
        if (workspace != null) {
            workspace.documents.values().forEach(StoredDocument::erase);
        }
    }

    /** Erases every expired workspace. Called on a timer; access also checks, so a late timer exposes nothing. */
    public synchronized int removeExpired() {
        Instant now = clock.instant();
        List<WorkspaceId> expired = workspaces.entrySet().stream()
                .filter(e -> !expiry(e.getValue()).isAfter(now)).map(Map.Entry::getKey).toList();
        expired.forEach(this::removeAll);
        return expired.size();
    }

    public synchronized int documentCount() {
        return workspaces.values().stream().mapToInt(w -> w.documents.size()).sum();
    }

    public synchronized long bytesHeld() {
        return workspaces.values().stream().flatMap(w -> w.documents.values().stream())
                .mapToLong(StoredDocument::heldBytes).sum();
    }

    private Optional<Workspace<R>> live(WorkspaceId owner) {
        Workspace<R> workspace = workspaces.get(owner);
        if (workspace == null) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (!expiry(workspace).isAfter(now)) {
            removeAll(owner);
            return Optional.empty();
        }
        return Optional.of(workspace);
    }

    private Instant expiry(Workspace<R> workspace) {
        Instant idle = workspace.lastUsed.plus(limits.idleTime());
        Instant latest = workspace.openedAt.plus(limits.maximumTime());
        return idle.isBefore(latest) ? idle : latest;
    }

    private String newId() {
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** PDF readers accept a header within the first 1024 bytes, so this check does too. */
    private static boolean looksLikePdf(byte[] content) {
        int window = Math.min(content.length - 4, SIGNATURE_WINDOW);
        for (int i = 0; i < window; i++) {
            if (content[i] == '%' && content[i + 1] == 'P' && content[i + 2] == 'D' && content[i + 3] == 'F'
                    && content[i + 4] == '-') {
                return true;
            }
        }
        return false;
    }

    private static String displayName(String fileName) {
        String name = fileName == null ? "" : fileName.replaceAll(".*[/\\\\]", "").replaceAll("\\p{C}", "").strip();
        if (name.isEmpty()) {
            return "document.pdf";
        }
        int length = name.codePointCount(0, name.length());
        return length <= MAX_NAME_LENGTH ? name
                : name.substring(0, name.offsetByCodePoints(0, MAX_NAME_LENGTH)) + "…";
    }
}
