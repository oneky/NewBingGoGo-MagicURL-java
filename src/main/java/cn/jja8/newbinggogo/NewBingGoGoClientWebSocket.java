package cn.jja8.newbinggogo;

import fi.iki.elonen.NanoWSD;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedList;

public class NewBingGoGoClientWebSocket extends WebSocketClient {
    private static final Logger LOG = LoggerFactory.getLogger(NewBingGoGoClientWebSocket.class);
    NewBingGoGoServerWebSocket newBingGoGoServerWebSocket;
    LinkedList<String> messList;
    public NewBingGoGoClientWebSocket(URI serverUri,NewBingGoGoServerWebSocket newBingGoGoServerWebSocket,LinkedList<String> messList) {
        super(serverUri);
        this.newBingGoGoServerWebSocket = newBingGoGoServerWebSocket;
        this.messList = messList;
    }

    @Override
    public void onOpen(ServerHandshake handshakedata) {
        for (String s : messList) {
            send(s);
        }
    }


    @Override
    public void onMessage(String message) {
        try {
            newBingGoGoServerWebSocket.send(message);
        } catch (IOException e) {
            LOG.warn("Failed to forward message to server WebSocket, closing client connection", e);
            close();
        }
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        NanoWSD.WebSocketFrame.CloseCode rcode = NanoWSD.WebSocketFrame.CloseCode.find(code);
        if(rcode==null){
            LOG.debug("Unknown WebSocket close code: {}, defaulting to NormalClosure", code);
            rcode = NanoWSD.WebSocketFrame.CloseCode.NormalClosure;
        }
        try {
            newBingGoGoServerWebSocket.close(rcode,reason,false);
        } catch (IOException e) {
            LOG.warn("Failed to close server WebSocket (code={}, reason={})", code, reason, e);
        }
    }

    @Override
    public void onError(Exception ex) {
        LOG.error("Client WebSocket error occurred", ex);
        close();
        try {
            String errorMessage = "{\"type\": 2,\"result\":{\"value\":\"Error\",\"message\":\"魔法服务器连接到bing聊天时发生错误"+ex+"\"}}";
            newBingGoGoServerWebSocket.send(errorMessage);
            newBingGoGoServerWebSocket.close(NanoWSD.WebSocketFrame.CloseCode.NormalClosure,"error",false);
        } catch (IOException e) {
            LOG.warn("Failed to send error message or close server WebSocket after client error", e);
        }
    }
}
