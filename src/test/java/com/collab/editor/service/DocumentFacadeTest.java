package com.collab.editor.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
}