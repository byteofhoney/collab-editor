package com.collab.editor.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One applied edit. Stored in the MongoDB collection "edit_log". */
@Document(collection = "edit_log")
public record EditLogEntry(@Id String id, String docId, int revision, String clientId,
                           String kind, int position, String text, int length,
                           Instant timestamp) {
}