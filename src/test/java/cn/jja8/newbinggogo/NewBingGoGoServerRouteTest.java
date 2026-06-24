package cn.jja8.newbinggogo;

import fi.iki.elonen.NanoHTTPD;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NewBingGoGoServerRouteTest {

    private NewBingGoGoServer server;

    @BeforeEach
    void setUp() {
        server = new NewBingGoGoServer(0);
    }

    private NanoHTTPD.IHTTPSession createMockSession(String uri, boolean hasUserAgent) {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        Map<String, String> headers = new HashMap<>();
        if (hasUserAgent) {
            headers.put("user-agent", "Mozilla/5.0");
        }
        headers.put("cookie", "test=value");
        headers.put("accept", "application/json");
        headers.put("accept-language", "en-US");
        when(session.getHeaders()).thenReturn(headers);
        when(session.getUri()).thenReturn(uri);
        when(session.getQueryParameterString()).thenReturn("param=value");
        when(session.getRemoteIpAddress()).thenReturn("127.0.0.1");
        return session;
    }

    @Test
    void serveHttp_noUserAgent_returnsError() {
        NanoHTTPD.IHTTPSession session = createMockSession("/turing/conversation/create", false);
        NanoHTTPD.Response response = server.serveHttp(session);
        assertNotNull(response);
        assertTrue(response.getMimeType().startsWith("application/json"));
    }

    @Test
    void serveHttp_unknownUrl_returnsUpdateError() {
        NanoHTTPD.IHTTPSession session = createMockSession("/unknown/path", true);
        NanoHTTPD.Response response = server.serveHttp(session);
        assertNotNull(response);
        assertTrue(response.getMimeType().startsWith("application/json"));
    }

    @Test
    void serveHttp_rootUrl_returnsUpdateError() {
        NanoHTTPD.IHTTPSession session = createMockSession("/", true);
        NanoHTTPD.Response response = server.serveHttp(session);
        assertNotNull(response);
        assertTrue(response.getMimeType().startsWith("application/json"));
    }

    @Test
    void openWebSocket_noUserAgent_returnsErrorWebSocket() {
        NanoHTTPD.IHTTPSession session = createMockSession("/sydney/ChatHub", false);
        assertNotNull(server.openWebSocket(session));
    }

    @Test
    void openWebSocket_invalidUrl_returnsErrorWebSocket() {
        NanoHTTPD.IHTTPSession session = createMockSession("/invalid/ws", true);
        assertNotNull(server.openWebSocket(session));
    }

    @Test
    void getReturnErrorWebSocket_returnsNonNull() {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        assertNotNull(NewBingGoGoServer.getReturnErrorWebSocket(session, "test error"));
    }
}
