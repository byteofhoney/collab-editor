package com.collab.editor.repository;

import com.collab.editor.model.EditLogEntry;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EditLogRepository extends MongoRepository<EditLogEntry, String> {

    /** Edits applied after the given revision, oldest first. Used by OT. */
    List<EditLogEntry> findByDocIdAndRevisionGreaterThanOrderByRevisionAsc(String docId, int revision);
}