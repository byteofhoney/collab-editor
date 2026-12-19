package com.collab.editor.websocket;

/** JSON message from the browser. Fields not used by a message type are null. */
public record ClientMessage(String type, String docId, String kind, Integer position,
                            String text, Integer length, Integer baseRevision) {
}