package cn.jja8.newbinggogo;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoWSD;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.ProtocolException;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class NewBingGoGoServer extends NanoWSD {
    private static final Set<String> ALLOWED_PROXY_HOSTS = Set.of(
            "www.bing.com",
            "sydney.bing.com"
    );

    private static final int RATE_LIMIT_MAX_REQUESTS = 60;
    private static final long RATE_LIMIT_WINDOW_MS = 60_000;
    private final ConcurrentHashMap<String, RateLimitEntry> rateLimitMap = new ConcurrentHashMap<>();

    private static String authToken = null;

    ScheduledExecutorService scheduledExecutorService = Executors.newSingleThreadScheduledExecutor();

    public static void main(String[] args) {
        if(args.length<1){
            System.err.print("需要指定运行端口号！");
            return;
        }
        authToken = System.getenv("AUTH_TOKEN");
        if (authToken != null && authToken.isBlank()) {
            authToken = null;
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
        scheduledExecutorService.scheduleAtFixedRate(this::cleanupRateLimitMap, 5, 5, TimeUnit.MINUTES);
    }

    @Override
    public Response serveHttp(IHTTPSession session) {
        if(!isUser(session)){
            return getReturnError("请求头无user-agent参数，拒绝请求！");
        }
        if(!isAuthenticated(session)){
            return getReturnError("认证失败，缺少有效的auth_token参数！");
        }
        String clientIp = getIp(session);
        if(!checkRateLimit(clientIp)){
            return getReturnError("请求过于频繁，请稍后再试！");
        }
        String ip = new Date()+":"+clientIp;
        String url = session.getUri();
        if(url.equals("/turing/conversation/create")){//创建聊天
            System.out.println(ip+":请求创建聊天");
            return goUrl(session,"https://www.bing.com/turing/conversation/create");
        }
        if(url.equals("/msrewards/api/v1/enroll")){//加入候补
            System.out.println(ip+":请求加入候补");
            return goUrl(session,"https://www.bing.com/msrewards/api/v1/enroll?"+session.getQueryParameterString());
        }
        if(url.equals("/images/create")){
            System.out.println(ip+":请求AI画图");
            HashMap<String,String> he = new HashMap<>();
            he.put("sec-fetch-site","same-origin");
            he.put("referer","https://www.bing.com/search?q=bingAI");
            Response re =  goUrl(session,"https://www.bing.com/images/create?"+session.getQueryParameterString(),he);
            re.setMimeType("text/html");
            return re;
        }
        if(url.startsWith("/images/create/async/results")){
            System.out.println(ip+":请求AI画图图片");
            String gogoUrl = url.replace("/images/create/async/results","https://www.bing.com/images/create/async/results");
            gogoUrl = gogoUrl+"?"+session.getQueryParameterString();
 //           /641f0e9c318346378e94e495ab61a703?q=a+dog&partner=sydney&showselective=1
            HashMap<String,String> he = new HashMap<>();
            he.put("sec-fetch-site","same-origin");
            he.put("referer","https://www.bing.com/images/create?partner=sydney&showselective=1&sude=1&kseed=7000");
            Response re = goUrl(session, gogoUrl,he);
            re.setMimeType("text/html");
            return re;
        }
        return getReturnError("由于NewBing策略更新，请更新NewBingGoGo到2023.4.3版本以上。");
    }

    @Override
    protected WebSocket openWebSocket(IHTTPSession handshake) {
        if(!isUser(handshake)){
            return getReturnErrorWebSocket(handshake,"请求头无user-agent参数，拒绝请求！");
        }
        if(!isAuthenticated(handshake)){
            return getReturnErrorWebSocket(handshake,"认证失败，缺少有效的auth_token参数！");
        }
        String clientIp = getIp(handshake);
        if(!checkRateLimit(clientIp)){
            return getReturnErrorWebSocket(handshake,"请求过于频繁，请稍后再试！");
        }
        String ip = new Date()+":"+getIp(handshake);
        String url = handshake.getUri();
        if(url.equals("/sydney/ChatHub")){
            System.out.println(ip+":创建魔法聊天连接");
            return new NewBingGoGoServerWebSocket(handshake,scheduledExecutorService);
        }
        return getReturnErrorWebSocket(handshake,"请求接口错误！");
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

    /*
     * 转发请求
     */
    public static NanoHTTPD.Response goUrl(NanoHTTPD.IHTTPSession session,String stringUrl){
        return goUrl(session,stringUrl,new HashMap<>(1));
    }


    public static NanoHTTPD.Response goUrl(NanoHTTPD.IHTTPSession session,String stringUrl,Map<String,String> addHeaders){
        URL url;
        try {
            url = new URL(stringUrl);
        } catch (MalformedURLException e) {
            return getReturnError("请求URL格式错误！");
        }

        if (!ALLOWED_PROXY_HOSTS.contains(url.getHost())) {
            return getReturnError("禁止访问的目标地址！");
        }

        HttpURLConnection urlConnection;
        try{
            urlConnection = (HttpURLConnection) url.openConnection();
        } catch (IOException e) {
           return getReturnError(e);
        }
        try {
            urlConnection.setRequestMethod("GET");
        } catch (ProtocolException e) {
            return getReturnError(e);
        }
        urlConnection.setDoOutput(false);
        urlConnection.setDoInput(true);
        urlConnection.setUseCaches(true);
        urlConnection.setInstanceFollowRedirects(true);
        urlConnection.setConnectTimeout(3000);

        //拷贝头信息
        Map<String,String> header = session.getHeaders();
        String[] b = {"cookie","user-agent","accept","accept-language"};
        for (String s : b) {
            String v = header.get(s);
            urlConnection.addRequestProperty(s,v);
        }
        //添加指定的头部信息
        addHeaders.forEach(urlConnection::addRequestProperty);

        //建立链接
        try {
            urlConnection.connect();
        } catch (IOException e) {
            return getReturnError(e);
        }
        int code;
        try{
            code = urlConnection.getResponseCode();
        } catch (IOException e) {
            return getReturnError(e);
        }
        //获取请求状态代码
        if(code!=200){
            urlConnection.disconnect();
            return getReturnError("此魔法链接服务器请求被bing拒绝！请稍后再试。错误代码:"+code);
        }

        //将数据全部读取然后关闭流和链接
        int len = urlConnection.getContentLength();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(Math.max(len, 0));
        try(InputStream inputStream = urlConnection.getInputStream()){
            for (int i = 0; i < len; i++) {
                byteArrayOutputStream.write(inputStream.read());
            }
        }catch (FileNotFoundException e){
            urlConnection.disconnect();
            return getReturnError("此魔法链接服务器无法正常工作，请求被bing拒绝！");
        }catch (IOException e) {
            urlConnection.disconnect();
            return getReturnError(e);
        }
        urlConnection.disconnect();

        //创建用于输出的流
        ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(byteArrayOutputStream.toByteArray());
        return NanoHTTPD.newFixedLengthResponse(
                Response.Status.OK,
                "application/json",
                byteArrayInputStream,
                len
        );
    }

    public static WebSocket getReturnErrorWebSocket(IHTTPSession session,String error){
        return new WebSocket(session) {
            @Override
            protected void onOpen(){
                String errorMessage = "{\"type\": 2,\"result\":{\"value\":\"Error\",\"message\":\""+escapeJsonString(error)+"\"}}";
                try{
                    this.send(errorMessage);
                    this.close(NanoWSD.WebSocketFrame.CloseCode.NormalClosure,"error",false);
                } catch (IOException ignored) {}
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

    public static NanoHTTPD.Response getReturnError(Throwable error){
        System.err.println("服务器内部发生未知错误: " + error);
        if (error != null) {
            error.printStackTrace();
        }
        return getReturnError("服务器内部发生未知错误!");
    }
    public static NanoHTTPD.Response getReturnError(String error){
        return getReturnError(error,null);
    }
    public static NanoHTTPD.Response getReturnError(String message,Throwable error){
        if (error != null) {
            System.err.println(message + " 详情: " + error);
            error.printStackTrace();
        }
        String r = "{\"result\":{\"value\":\"error\",\"message\":\""+escapeJsonString(message)+"\"}}";
        return NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.OK,"application/json",r);
    }

    /**
     * 转义成json字符串
     * */
    public static String escapeJsonString(String input) {
        return input
                .replace("\\","\\\\")
                .replace("\n","\\n")
                .replace("\r","\\r")
                .replace("\t","\\t")
                .replace("\"","\\\"");
    }
    public static boolean isAuthenticated(IHTTPSession session) {
        if (authToken == null) {
            return true;
        }
        String queryString = session.getQueryParameterString();
        if (queryString != null) {
            for (String param : queryString.split("&")) {
                String[] kv = param.split("=", 2);
                if (kv.length == 2 && "auth_token".equals(kv[0]) && authToken.equals(kv[1])) {
                    return true;
                }
            }
        }
        String headerToken = session.getHeaders().get("x-auth-token");
        return authToken.equals(headerToken);
    }

    private boolean checkRateLimit(String ip) {
        long now = System.currentTimeMillis();
        RateLimitEntry entry = rateLimitMap.computeIfAbsent(ip, k -> new RateLimitEntry(now));
        synchronized (entry) {
            if (now - entry.windowStart > RATE_LIMIT_WINDOW_MS) {
                entry.windowStart = now;
                entry.count.set(0);
            }
            return entry.count.incrementAndGet() <= RATE_LIMIT_MAX_REQUESTS;
        }
    }

    private void cleanupRateLimitMap() {
        long now = System.currentTimeMillis();
        rateLimitMap.entrySet().removeIf(e -> now - e.getValue().windowStart > RATE_LIMIT_WINDOW_MS * 2);
    }

    private static class RateLimitEntry {
        volatile long windowStart;
        final AtomicInteger count = new AtomicInteger(0);
        RateLimitEntry(long windowStart) {
            this.windowStart = windowStart;
        }
    }

}
