package cn.jja8.newbinggogo;

import cn.jja8.newbinggogo.util.ResponseBuilder;
import fi.iki.elonen.NanoWSD;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedList;

public class NewBingGoGoClientWebSocket extends WebSocketClient {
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
            close();
        }
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        NanoWSD.WebSocketFrame.CloseCode rcode = NanoWSD.WebSocketFrame.CloseCode.find(code);
        if(rcode==null){
            rcode = NanoWSD.WebSocketFrame.CloseCode.NormalClosure;
        }
        try {
            newBingGoGoServerWebSocket.close(rcode,reason,false);
        } catch (IOException e) {

        }
    }

    @Override
    public void onError(Exception ex) {
        close();
        ResponseBuilder.sendWebSocketErrorAndClose(newBingGoGoServerWebSocket,
                "魔法服务器连接到bing聊天时发生错误" + ex);
    }
}
