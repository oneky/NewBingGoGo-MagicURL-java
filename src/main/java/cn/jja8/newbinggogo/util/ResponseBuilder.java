package cn.jja8.newbinggogo.util;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoWSD;

import java.io.IOException;

public class ResponseBuilder {

    private ResponseBuilder() {}

    /**
     * Build a WebSocket error JSON message (type 2 format used by Bing ChatHub).
     */
    public static String buildWebSocketErrorJson(String message) {
        return "{\"type\": 2,\"result\":{\"value\":\"Error\",\"message\":\""
                + JsonUtils.escapeJsonString(message) + "\"}}";
    }

    /**
     * Build an HTTP error JSON response body.
     */
    public static String buildHttpErrorJson(String message) {
        return "{\"result\":{\"value\":\"error\",\"message\":\""
                + JsonUtils.escapeJsonString(message) + "\"}}";
    }

    /**
     * Send an error message over a WebSocket and close it.
     */
    public static void sendWebSocketErrorAndClose(NanoWSD.WebSocket ws, String message) {
        try {
            ws.send(buildWebSocketErrorJson(message));
            ws.close(NanoWSD.WebSocketFrame.CloseCode.NormalClosure, "error", false);
        } catch (IOException ignored) {
        }
    }

    /**
     * Create an HTTP error response with the standard JSON format.
     */
    public static NanoHTTPD.Response httpError(String message) {
        return httpError(message, null, true);
    }

    /**
     * Create an HTTP error response from a Throwable.
     */
    public static NanoHTTPD.Response httpError(Throwable error) {
        return httpError("服务器内部发生未知错误!", error, true);
    }

    /**
     * Create an HTTP error response with optional Throwable details.
     *
     * @param all whether to include full stack trace
     */
    public static NanoHTTPD.Response httpError(String message, Throwable error, boolean all) {
        String body;
        if (error == null) {
            body = buildHttpErrorJson(message);
        } else if (all) {
            body = buildHttpErrorJson(message + "详情:" + JsonUtils.throwableToString(error));
        } else {
            body = buildHttpErrorJson(message + "详情:" + error);
        }
        return NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.OK, "application/json", body);
    }
}
