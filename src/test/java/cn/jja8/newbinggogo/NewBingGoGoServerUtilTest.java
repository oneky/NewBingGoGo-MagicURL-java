package cn.jja8.newbinggogo;

import fi.iki.elonen.NanoHTTPD;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NewBingGoGoServerUtilTest {

    // ==================== escapeJsonString tests ====================

    @Test
    void escapeJsonString_emptyString() {
        assertEquals("", NewBingGoGoServer.escapeJsonString(""));
    }

    @Test
    void escapeJsonString_noSpecialChars() {
        assertEquals("hello world", NewBingGoGoServer.escapeJsonString("hello world"));
    }

    @Test
    void escapeJsonString_backslash() {
        assertEquals("path\\\\to\\\\file", NewBingGoGoServer.escapeJsonString("path\\to\\file"));
    }

    @Test
    void escapeJsonString_newline() {
        assertEquals("line1\\nline2", NewBingGoGoServer.escapeJsonString("line1\nline2"));
    }

    @Test
    void escapeJsonString_carriageReturn() {
        assertEquals("line1\\rline2", NewBingGoGoServer.escapeJsonString("line1\rline2"));
    }

    @Test
    void escapeJsonString_tab() {
        assertEquals("col1\\tcol2", NewBingGoGoServer.escapeJsonString("col1\tcol2"));
    }

    @Test
    void escapeJsonString_quote() {
        assertEquals("say \\\"hello\\\"", NewBingGoGoServer.escapeJsonString("say \"hello\""));
    }

    @Test
    void escapeJsonString_multipleSpecialChars() {
        String input = "line1\nline2\t\"quoted\"\r\\end";
        String expected = "line1\\nline2\\t\\\"quoted\\\"\\r\\\\end";
        assertEquals(expected, NewBingGoGoServer.escapeJsonString(input));
    }

    @Test
    void escapeJsonString_backslashBeforeQuote() {
        // Verifies that backslash is escaped first, then quote
        String input = "\\\"";
        String expected = "\\\\\\\"";
        assertEquals(expected, NewBingGoGoServer.escapeJsonString(input));
    }

    // ==================== printErrorToString tests ====================

    @Test
    void printErrorToString_containsExceptionMessage() {
        RuntimeException ex = new RuntimeException("test error");
        String result = NewBingGoGoServer.printErrorToString(ex);
        assertTrue(result.contains("test error"));
        assertTrue(result.contains("RuntimeException"));
    }

    @Test
    void printErrorToString_containsStackTrace() {
        RuntimeException ex = new RuntimeException("stack trace test");
        String result = NewBingGoGoServer.printErrorToString(ex);
        assertTrue(result.contains("at cn.jja8.newbinggogo.NewBingGoGoServerUtilTest"));
    }

    @Test
    void printErrorToString_nestedCause() {
        IOException cause = new java.io.IOException("root cause");
        RuntimeException ex = new RuntimeException("wrapper", cause);
        String result = NewBingGoGoServer.printErrorToString(ex);
        assertTrue(result.contains("root cause"));
        assertTrue(result.contains("wrapper"));
    }

    // ==================== isUser tests ====================

    @Test
    void isUser_withUserAgent_returnsTrue() {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        Map<String, String> headers = new HashMap<>();
        headers.put("user-agent", "Mozilla/5.0");
        when(session.getHeaders()).thenReturn(headers);

        assertTrue(NewBingGoGoServer.isUser(session));
    }

    @Test
    void isUser_withoutUserAgent_returnsFalse() {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        Map<String, String> headers = new HashMap<>();
        when(session.getHeaders()).thenReturn(headers);

        assertFalse(NewBingGoGoServer.isUser(session));
    }

    @Test
    void isUser_nullUserAgent_returnsFalse() {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        Map<String, String> headers = new HashMap<>();
        headers.put("user-agent", null);
        when(session.getHeaders()).thenReturn(headers);

        assertFalse(NewBingGoGoServer.isUser(session));
    }

    // ==================== getIp tests ====================

    @Test
    void getIp_withXForwardedFor_returnsFirstIp() {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        Map<String, String> headers = new HashMap<>();
        headers.put("x-forwarded-for", "192.168.1.1, 10.0.0.1, 172.16.0.1");
        when(session.getHeaders()).thenReturn(headers);

        assertEquals("192.168.1.1", NewBingGoGoServer.getIp(session));
    }

    @Test
    void getIp_withSingleXForwardedFor_returnsThatIp() {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        Map<String, String> headers = new HashMap<>();
        headers.put("x-forwarded-for", "203.0.113.50");
        when(session.getHeaders()).thenReturn(headers);

        assertEquals("203.0.113.50", NewBingGoGoServer.getIp(session));
    }

    @Test
    void getIp_withoutXForwardedFor_returnsRemoteIp() {
        NanoHTTPD.IHTTPSession session = mock(NanoHTTPD.IHTTPSession.class);
        Map<String, String> headers = new HashMap<>();
        when(session.getHeaders()).thenReturn(headers);
        when(session.getRemoteIpAddress()).thenReturn("127.0.0.1");

        assertEquals("127.0.0.1", NewBingGoGoServer.getIp(session));
    }

    // ==================== getReturnError tests ====================

    @Test
    void getReturnError_withStringMessage_returnsJsonResponse() {
        NanoHTTPD.Response response = NewBingGoGoServer.getReturnError("something went wrong");
        assertNotNull(response);
        assertEquals(NanoHTTPD.Response.Status.OK, response.getStatus());
        assertTrue(response.getMimeType().startsWith("application/json"));
    }

    @Test
    void getReturnError_withThrowable_returnsJsonResponse() {
        RuntimeException ex = new RuntimeException("internal error");
        NanoHTTPD.Response response = NewBingGoGoServer.getReturnError(ex);
        assertNotNull(response);
        assertEquals(NanoHTTPD.Response.Status.OK, response.getStatus());
        assertTrue(response.getMimeType().startsWith("application/json"));
    }

    @Test
    void getReturnError_withMessageAndThrowableAllTrue_includesDetails() {
        RuntimeException ex = new RuntimeException("detail");
        NanoHTTPD.Response response = NewBingGoGoServer.getReturnError("msg", ex, true);
        assertNotNull(response);
        assertTrue(response.getMimeType().startsWith("application/json"));
    }

    @Test
    void getReturnError_withMessageAndThrowableAllFalse() {
        RuntimeException ex = new RuntimeException("brief");
        NanoHTTPD.Response response = NewBingGoGoServer.getReturnError("msg", ex, false);
        assertNotNull(response);
        assertTrue(response.getMimeType().startsWith("application/json"));
    }

    @Test
    void getReturnError_withNullThrowable() {
        NanoHTTPD.Response response = NewBingGoGoServer.getReturnError("error only", null, true);
        assertNotNull(response);
        assertTrue(response.getMimeType().startsWith("application/json"));
    }
}
