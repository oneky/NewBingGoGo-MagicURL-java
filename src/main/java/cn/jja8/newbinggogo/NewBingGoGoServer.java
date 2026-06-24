package cn.jja8.newbinggogo;

import cn.jja8.newbinggogo.util.HttpProxyUtils;
import cn.jja8.newbinggogo.util.ResponseBuilder;
import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoWSD;

import java.io.*;
import java.util.Date;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

public class NewBingGoGoServer extends NanoWSD {
    ScheduledExecutorService scheduledExecutorService = Executors.newSingleThreadScheduledExecutor();
    public static void main(String[] args) {
        if(args.length<1){
            System.err.print("需要指定运行端口号！");
            return;
        }
        try{
            int porint = Integer.parseInt(args[0]);
            System.out.println("程序已在"+porint+"端口上启动.");
            new NewBingGoGoServer(porint).start(5000,false);
        }catch(Throwable s){
            s.printStackTrace();
        }
    }
    public NewBingGoGoServer(int port) {
        super(port);
    }

    @Override
    public Response serveHttp(IHTTPSession session) {
        if(!isUser(session)){
            return ResponseBuilder.httpError("请求头无user-agent参数，拒绝请求！");
        }
        String ip = new Date()+":"+getIp(session);
        String url = session.getUri();
        if(url.equals("/turing/conversation/create")){//创建聊天
            System.out.println(ip+":请求创建聊天");
            return HttpProxyUtils.proxyGet(session,"https://www.bing.com/turing/conversation/create");
        }
        if(url.equals("/msrewards/api/v1/enroll")){//加入候补
            System.out.println(ip+":请求加入候补");
            return HttpProxyUtils.proxyGet(session,"https://www.bing.com/msrewards/api/v1/enroll?"+session.getQueryParameterString());
        }
        if(url.equals("/images/create")){
            System.out.println(ip+":请求AI画图");
            return HttpProxyUtils.proxyImageRequest(session,
                    "https://www.bing.com/images/create?"+session.getQueryParameterString(),
                    "https://www.bing.com/search?q=bingAI");
        }
        if(url.startsWith("/images/create/async/results")){
            System.out.println(ip+":请求AI画图图片");
            String gogoUrl = url.replace("/images/create/async/results","https://www.bing.com/images/create/async/results");
            gogoUrl = gogoUrl+"?"+session.getQueryParameterString();
            return HttpProxyUtils.proxyImageRequest(session, gogoUrl,
                    "https://www.bing.com/images/create?partner=sydney&showselective=1&sude=1&kseed=7000");
        }
        return ResponseBuilder.httpError("由于NewBing策略更新，请更新NewBingGoGo到2023.4.3版本以上。");
    }

    @Override
    protected WebSocket openWebSocket(IHTTPSession handshake) {
        if(!isUser(handshake)){
            return createErrorWebSocket(handshake,"请求头无user-agent参数，拒绝请求！");
        }
        String ip = new Date()+":"+getIp(handshake);
        String url = handshake.getUri();
        if(url.equals("/sydney/ChatHub")){
            System.out.println(ip+":创建魔法聊天连接");
            return new NewBingGoGoServerWebSocket(handshake,scheduledExecutorService);
        }
        return createErrorWebSocket(handshake,"请求接口错误！");
    }

    public static boolean isUser(IHTTPSession session){
        String ua = session.getHeaders().get("user-agent");
        return ua!=null;
    }
    public static String getIp(IHTTPSession session){
        String ip = session.getHeaders().get("x-forwarded-for");
        if (ip==null){
            ip = session.getRemoteIpAddress();
        }else {
            ip = ip.split(",")[0];
        }
        return ip;
    }

    public static WebSocket createErrorWebSocket(IHTTPSession session, String error){
        return new WebSocket(session) {
            @Override
            protected void onOpen(){
                ResponseBuilder.sendWebSocketErrorAndClose(this, error);
            }
            @Override
            protected void onClose(WebSocketFrame.CloseCode code, String reason, boolean initiatedByRemote) {}
            @Override
            protected void onMessage(WebSocketFrame message) {}
            @Override
            protected void onPong(WebSocketFrame pong) {}
            @Override
            protected void onException(IOException exception) {}
        };
    }

}
