package com.collab.editor.service;

import com.collab.editor.conflict.ConflictResolutionStrategy;
import com.collab.editor.event.DocumentEditedEvent;
import com.collab.editor.model.EditLogEntry;
import com.collab.editor.model.TextDocument;
import com.collab.editor.operation.DeleteOperation;
import com.collab.editor.operation.EditOperation;
import com.collab.editor.operation.InsertOperation;
import com.collab.editor.repository.DocumentRepository;
import com.collab.editor.repository.EditLogRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Facade pattern: one simple entry point for the communication layer.
 * Hides the strategy, the repositories and the event publishing.
 * Methods are synchronized so only one edit is processed at a time.
 */
@Service
public class DocumentFacade {

    private final DocumentRepository documents;
    private final EditLogRepository editLog;
    private final ConflictResolutionStrategy strategy;
    private final ApplicationEventPublisher publisher;

    public DocumentFacade(DocumentRepository documents, EditLogRepository editLog,
                          ConflictResolutionStrategy strategy,
                          ApplicationEventPublisher publisher) {
        this.documents = documents;
        this.editLog = editLog;
        this.strategy = strategy;
        this.publisher = publisher;
    }

    /** Returns the document, creating an empty one if it does not exist yet. */
    public synchronized TextDocument join(String docId) {
        Optional<TextDocument> existing = documents.findById(docId);
        if (existing.isPresent()) {
            return existing.get();
        }
        TextDocument created = TextDocument.empty(docId);
        documents.save(created);
        return created;
    }

    /** Applies one edit and returns the document's revision afterwards. */
    public synchronized int applyEdit(EditOperation incoming) {
        TextDocument document = documents.findById(incoming.docId())
                .orElseGet(() -> TextDocument.empty(incoming.docId()));

        List<EditOperation> applied = editLog
                .findByDocIdAndRevisionGreaterThanOrderByRevisionAsc(
                        incoming.docId(), incoming.baseRevision())
                .stream()
                .map(DocumentFacade::toOperation)
                .toList();

        List<EditOperation> resolved = strategy.resolve(incoming, applied);
        if (resolved.isEmpty()) {
            return document.getRevision(); // the edit changed nothing
        }

        // Work on a copy first, so nothing is saved if one of the edits is invalid.
        String text = document.getContent();
        int revision = document.getRevision();
        List<EditLogEntry> entries = new ArrayList<>();
        List<DocumentEditedEvent> events = new ArrayList<>();
        for (EditOperation operation : resolved) {
            text = operation.apply(text);
            revision++;
            entries.add(toEntry(operation, revision));
            events.add(new DocumentEditedEvent(
                    incoming.docId(), operation, revision, incoming.clientId()));
        }

        document.setContent(text);
        document.setRevision(revision);
        document.setUpdatedAt(Instant.now());
        documents.save(document);
        entries.forEach(editLog::save);
        events.forEach(publisher::publishEvent);
        return revision;
    }

    private static EditOperation toOperation(EditLogEntry entry) {
        int base = entry.revision() - 1;
        if ("insert".equals(entry.kind())) {
            return new InsertOperation(entry.docId(), entry.clientId(), base,
                    entry.position(), entry.text());
        }
        return new DeleteOperation(entry.docId(), entry.clientId(), base,
                entry.position(), entry.length());
    }

    private static EditLogEntry toEntry(EditOperation operation, int revision) {
        if (operation instanceof InsertOperation insert) {
            return new EditLogEntry(null, insert.docId(), revision, insert.clientId(),
                    "insert", insert.position(), insert.text(), 0, Instant.now());
        }
        if (operation instanceof DeleteOperation delete) {
            return new EditLogEntry(null, delete.docId(), revision, delete.clientId(),
                    "delete", delete.position(), null, delete.length(), Instant.now());
        }
        throw new IllegalStateException("Unknown operation type");
    }
}