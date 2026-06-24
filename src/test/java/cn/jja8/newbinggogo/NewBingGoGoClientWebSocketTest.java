package cn.jja8.newbinggogo;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoWSD;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedList;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NewBingGoGoClientWebSocketTest {

    private NewBingGoGoClientWebSocket clientWebSocket;
    private NewBingGoGoServerWebSocket serverWebSocket;
    private LinkedList<String> messList;

    @BeforeEach
    void setUp() {
        serverWebSocket = mock(NewBingGoGoServerWebSocket.class);
        messList = new LinkedList<>();
        URI uri = URI.create("wss://sydney.bing.com/sydney/ChatHub");
        clientWebSocket = new NewBingGoGoClientWebSocket(uri, serverWebSocket, messList);
    }

    @Test
    void constructor_setsFields() {
        assertNotNull(clientWebSocket);
        assertSame(serverWebSocket, clientWebSocket.newBingGoGoServerWebSocket);
        assertSame(messList, clientWebSocket.messList);
    }

    @Test
    void onOpen_sendsBufferedMessages() throws Exception {
        messList.add("message1");
        messList.add("message2");

        NewBingGoGoClientWebSocket spyClient = spy(clientWebSocket);
        doNothing().when(spyClient).send(anyString());

        spyClient.onOpen(null);

        verify(spyClient).send("message1");
        verify(spyClient).send("message2");
    }

    @Test
    void onOpen_emptyMessageList_sendsNothing() {
        NewBingGoGoClientWebSocket spyClient = spy(clientWebSocket);
        doNothing().when(spyClient).send(anyString());

        spyClient.onOpen(null);

        verify(spyClient, never()).send(anyString());
    }

    @Test
    void onMessage_forwardsToServer() throws Exception {
        doNothing().when(serverWebSocket).send(anyString());
        clientWebSocket.onMessage("test message");
        verify(serverWebSocket).send("test message");
    }

    @Test
    void onMessage_serverThrowsIOException_closesClient() throws Exception {
        doThrow(new IOException("send failed")).when(serverWebSocket).send(anyString());

        NewBingGoGoClientWebSocket spyClient = spy(clientWebSocket);
        doNothing().when(spyClient).close();

        spyClient.onMessage("test message");
        verify(spyClient).close();
    }

    @Test
    void onClose_closesServerWebSocket() throws Exception {
        doNothing().when(serverWebSocket).close(any(), anyString(), anyBoolean());
        clientWebSocket.onClose(1000, "normal", true);
        verify(serverWebSocket).close(eq(NanoWSD.WebSocketFrame.CloseCode.NormalClosure), eq("normal"), eq(false));
    }

    @Test
    void onClose_unknownCode_usesNormalClosure() throws Exception {
        doNothing().when(serverWebSocket).close(any(), anyString(), anyBoolean());
        clientWebSocket.onClose(9999, "unknown", false);
        verify(serverWebSocket).close(eq(NanoWSD.WebSocketFrame.CloseCode.NormalClosure), eq("unknown"), eq(false));
    }

    @Test
    void onClose_serverThrowsIOException_doesNotPropagate() throws Exception {
        doThrow(new IOException("close failed")).when(serverWebSocket).close(any(), anyString(), anyBoolean());
        assertDoesNotThrow(() -> clientWebSocket.onClose(1000, "normal", true));
    }

    @Test
    void onError_closesAndSendsErrorToServer() throws Exception {
        NewBingGoGoClientWebSocket spyClient = spy(clientWebSocket);
        doNothing().when(spyClient).close();
        doNothing().when(serverWebSocket).send(anyString());
        doNothing().when(serverWebSocket).close(any(), anyString(), anyBoolean());

        RuntimeException ex = new RuntimeException("connection failed");
        spyClient.onError(ex);

        verify(spyClient).close();
        verify(serverWebSocket).send(contains("connection failed"));
        verify(serverWebSocket).close(eq(NanoWSD.WebSocketFrame.CloseCode.NormalClosure), eq("error"), eq(false));
    }

    @Test
    void onError_serverSendThrowsIOException_doesNotPropagate() throws Exception {
        NewBingGoGoClientWebSocket spyClient = spy(clientWebSocket);
        doNothing().when(spyClient).close();
        doThrow(new IOException("send failed")).when(serverWebSocket).send(anyString());

        assertDoesNotThrow(() -> spyClient.onError(new RuntimeException("err")));
    }
}
