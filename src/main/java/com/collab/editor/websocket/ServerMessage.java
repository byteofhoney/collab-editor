package com.collab.editor.websocket;

import com.fasterxml.jackson.annotation.JsonInclude;

/** JSON message sent to the browser. Fields that are null are left out. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ServerMessage(String type, String clientId, String docId, String text,
                            String kind, Integer position, Integer length,
                            Integer revision, String strategy, String message) {

    public static ServerMessage init(String docId, String clientId, String text,
                                     int revision, String strategy) {
        return new ServerMessage("init", clientId, docId, text, null, null, null,
                revision, strategy, null);
    }

    public static ServerMessage ack(int revision) {
        return new ServerMessage("ack", null, null, null, null, null, null,
                revision, null, null);
    }

    public static ServerMessage error(String message) {
        return new ServerMessage("error", null, null, null, null, null, null,
                null, null, message);
    }

    public static ServerMessage op(String kind, Integer position, String text,
                                   Integer length, int revision, String clientId) {
        return new ServerMessage("op", clientId, null, text, kind, position, length,
                revision, null, null);
    }
}

