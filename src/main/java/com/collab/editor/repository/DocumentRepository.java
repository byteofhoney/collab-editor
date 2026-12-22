package com.collab.editor.repository;

import com.collab.editor.model.TextDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface DocumentRepository extends MongoRepository<TextDocument, String> {
}