package com.collab.editor.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One shared document. Stored in the MongoDB collection "documents". */
@Document(collection = "documents")
public class TextDocument {

    @Id
    private final String id;
    private String content;
    private int revision;
    private Instant updatedAt;

    public TextDocument(String id, String content, int revision, Instant updatedAt) {
        this.id = id;
        this.content = content;
        this.revision = revision;
        this.updatedAt = updatedAt;
    }

    public static TextDocument empty(String id) {
        return new TextDocument(id, "", 0, Instant.now());
    }

    public String getId() { return id; }

    public String getContent() { return content; }

    public int getRevision() { return revision; }

    public Instant getUpdatedAt() { return updatedAt; }

    public void setContent(String content) { this.content = content; }

    public void setRevision(int revision) { this.revision = revision; }

    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}