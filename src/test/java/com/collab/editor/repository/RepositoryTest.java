package com.collab.editor.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.collab.editor.model.EditLogEntry;
import com.collab.editor.model.TextDocument;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Needs MongoDB running on localhost:27017. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "spring.mongodb.uri=mongodb://localhost:27017/collab_editor_test")
class RepositoryTest {

    @Autowired
    private DocumentRepository documents;

    @Autowired
    private EditLogRepository editLog;

    @AfterEach
    void cleanUp() {
        documents.deleteAll();
        editLog.deleteAll();
    }

    @Test
    void savesAndLoadsADocument() {
        TextDocument doc = TextDocument.empty("main");
        doc.setContent("hello");
        doc.setRevision(3);
        documents.save(doc);

        TextDocument loaded = documents.findById("main").orElseThrow();
        assertEquals("hello", loaded.getContent());
        assertEquals(3, loaded.getRevision());
    }

    @Test
    void unknownDocumentIsEmpty() {
        assertTrue(documents.findById("nothing").isEmpty());
    }

    @Test
    void findsEditsAfterARevisionInOrder() {
        editLog.save(entry("main", 3));
        editLog.save(entry("main", 1));
        editLog.save(entry("main", 2));
        editLog.save(entry("other", 5));

        List<EditLogEntry> result =
                editLog.findByDocIdAndRevisionGreaterThanOrderByRevisionAsc("main", 1);

        assertEquals(2, result.size());
        assertEquals(2, result.get(0).revision());
        assertEquals(3, result.get(1).revision());
    }

    private EditLogEntry entry(String docId, int revision) {
        return new EditLogEntry(null, docId, revision, "c1", "insert", 0, "X", 0, Instant.now());
    }
}