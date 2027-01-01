package com.collab.editor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.collab.editor.conflict.LastWriteWinsStrategy;
import com.collab.editor.event.DocumentEditedEvent;
import com.collab.editor.model.EditLogEntry;
import com.collab.editor.model.TextDocument;
import com.collab.editor.operation.InsertOperation;
import com.collab.editor.operation.InvalidOperationException;
import com.collab.editor.repository.DocumentRepository;
import com.collab.editor.repository.EditLogRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import static org.mockito.Mockito.times;
import com.collab.editor.conflict.OperationalTransformStrategy;
import com.collab.editor.operation.DeleteOperation;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class DocumentFacadeTest {

    @Mock
    private DocumentRepository documents;

    @Mock
    private EditLogRepository editLog;

    @Mock
    private ApplicationEventPublisher publisher;

    private DocumentFacade facade;

    @BeforeEach
    void setUp() {
        facade = new DocumentFacade(documents, editLog, new LastWriteWinsStrategy(), publisher);
    }

    private TextDocument document(String text, int revision) {
        return new TextDocument("main", text, revision, Instant.now());
    }

    @Test
    void joinCreatesAnEmptyDocumentWhenMissing() {
        when(documents.findById("main")).thenReturn(Optional.empty());

        TextDocument result = facade.join("main");

        assertEquals("", result.getContent());
        assertEquals(0, result.getRevision());
        verify(documents).save(result);
    }

    @Test
    void joinReturnsTheStoredDocument() {
        when(documents.findById("main")).thenReturn(Optional.of(document("abc", 4)));

        TextDocument result = facade.join("main");

        assertEquals("abc", result.getContent());
        assertEquals(4, result.getRevision());
        verify(documents, never()).save(any());
    }

    @Test
    void applyEditUpdatesTextRevisionLogAndPublishesEvent() {
        when(documents.findById("main")).thenReturn(Optional.of(document("abc", 0)));

        int revision = facade.applyEdit(new InsertOperation("main", "c1", 0, 1, "X"));

        assertEquals(1, revision);

        ArgumentCaptor<TextDocument> saved = ArgumentCaptor.forClass(TextDocument.class);
        verify(documents).save(saved.capture());
        assertEquals("aXbc", saved.getValue().getContent());
        assertEquals(1, saved.getValue().getRevision());

        ArgumentCaptor<EditLogEntry> entry = ArgumentCaptor.forClass(EditLogEntry.class);
        verify(editLog).save(entry.capture());
        assertEquals("insert", entry.getValue().kind());
        assertEquals(1, entry.getValue().revision());

        ArgumentCaptor<DocumentEditedEvent> event =
                ArgumentCaptor.forClass(DocumentEditedEvent.class);
        verify(publisher).publishEvent(event.capture());
        assertEquals("c1", event.getValue().senderClientId());
        assertEquals(1, event.getValue().revision());
    }

    @Test
    void invalidEditIsNotSavedOrPublished() {
        when(documents.findById("main")).thenReturn(Optional.of(document("abc", 0)));

        assertThrows(InvalidOperationException.class,
                () -> facade.applyEdit(new InsertOperation("main", "c1", 0, 10, "X")));

        verify(documents, never()).save(any());
        verifyNoInteractions(publisher);
    }
    @Test
    void otAdjustsAnEditMadeOnAnOldRevision() {
        // "abc" at revision 0, then A inserted X at 1 -> "aXbc", revision 1.
        when(documents.findById("main")).thenReturn(Optional.of(document("aXbc", 1)));
        when(editLog.findByDocIdAndRevisionGreaterThanOrderByRevisionAsc("main", 0))
                .thenReturn(List.of(new EditLogEntry(null, "main", 1, "c1", "insert",
                        1, "X", 0, Instant.now())));
        DocumentFacade otFacade = new DocumentFacade(
                documents, editLog, new OperationalTransformStrategy(), publisher);

        int revision = otFacade.applyEdit(new InsertOperation("main", "c2", 0, 2, "Y"));

        assertEquals(2, revision);
        ArgumentCaptor<TextDocument> saved = ArgumentCaptor.forClass(TextDocument.class);
        verify(documents).save(saved.capture());
        assertEquals("aXbYc", saved.getValue().getContent());
    }

    @Test
    void aSplitDeleteIsSavedAndPublishedAsTwoEdits() {
        // "abcdef", then A inserted XY at 3 -> "abcXYdef", revision 1.
        when(documents.findById("main")).thenReturn(Optional.of(document("abcXYdef", 1)));
        when(editLog.findByDocIdAndRevisionGreaterThanOrderByRevisionAsc("main", 0))
                .thenReturn(List.of(new EditLogEntry(null, "main", 1, "c1", "insert",
                        3, "XY", 0, Instant.now())));
        DocumentFacade otFacade = new DocumentFacade(
                documents, editLog, new OperationalTransformStrategy(), publisher);

        int revision = otFacade.applyEdit(new DeleteOperation("main", "c2", 0, 1, 4));

        assertEquals(3, revision);
        ArgumentCaptor<TextDocument> saved = ArgumentCaptor.forClass(TextDocument.class);
        verify(documents).save(saved.capture());
        assertEquals("aXYf", saved.getValue().getContent());
        verify(editLog, times(2)).save(any(EditLogEntry.class));
        verify(publisher, times(2)).publishEvent(any(DocumentEditedEvent.class));
    }
    @Test
    void ackIsSentWhileTheLockIsHeld() {
        when(documents.findById("main")).thenReturn(Optional.of(document("abc", 0)));
        boolean[] heldLock = new boolean[1];
        int[] acked = new int[1];

        facade.applyEdit(new InsertOperation("main", "c1", 0, 1, "X"), revision -> {
            heldLock[0] = Thread.holdsLock(facade);
            acked[0] = revision;
        });

        assertTrue(heldLock[0]);
        assertEquals(1, acked[0]);
    }

    @Test
    void joinCallbackRunsWhileTheLockIsHeld() {
        when(documents.findById("main")).thenReturn(Optional.of(document("abc", 4)));
        boolean[] heldLock = new boolean[1];

        facade.join("main", doc -> heldLock[0] = Thread.holdsLock(facade));

        assertTrue(heldLock[0]);
    }

    @Test
    void ackIsStillSentWhenAnEditBecomesEmpty() {
        // "abcdef": A deleted "abc" (revision 1). B's delete of "b" (base 0) becomes empty.
        when(documents.findById("main")).thenReturn(Optional.of(document("def", 1)));
        when(editLog.findByDocIdAndRevisionGreaterThanOrderByRevisionAsc("main", 0))
                .thenReturn(List.of(new EditLogEntry(null, "main", 1, "c1", "delete",
                        0, null, 3, Instant.now())));
        DocumentFacade otFacade = new DocumentFacade(
                documents, editLog, new OperationalTransformStrategy(), publisher);
        int[] acked = new int[1];

        otFacade.applyEdit(new DeleteOperation("main", "c2", 0, 1, 1), revision -> acked[0] = revision);

        assertEquals(1, acked[0]);
        verify(documents, never()).save(any());
    }
}
