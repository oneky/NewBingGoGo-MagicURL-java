package cn.jja8.newbinggogo.util;

import fi.iki.elonen.NanoHTTPD;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.ProtocolException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public class HttpProxyUtils {

    private static final String[] FORWARDED_HEADERS = {"cookie", "user-agent", "accept", "accept-language"};

    private HttpProxyUtils() {}

    /**
     * Proxy a GET request to the target URL, forwarding selected headers.
     */
    public static NanoHTTPD.Response proxyGet(NanoHTTPD.IHTTPSession session, String stringUrl) {
        return proxyGet(session, stringUrl, new HashMap<>(1));
    }

    /**
     * Proxy a GET request to the target URL with additional headers.
     */
    public static NanoHTTPD.Response proxyGet(NanoHTTPD.IHTTPSession session, String stringUrl, Map<String, String> addHeaders) {
        URL url;
        try {
            url = new URL(stringUrl);
        } catch (MalformedURLException e) {
            return ResponseBuilder.httpError(e);
        }

        HttpURLConnection urlConnection;
        try {
            urlConnection = (HttpURLConnection) url.openConnection();
        } catch (IOException e) {
            return ResponseBuilder.httpError(e);
        }
        try {
            urlConnection.setRequestMethod("GET");
        } catch (ProtocolException e) {
            return ResponseBuilder.httpError(e);
        }
        urlConnection.setDoOutput(false);
        urlConnection.setDoInput(true);
        urlConnection.setUseCaches(true);
        urlConnection.setInstanceFollowRedirects(true);
        urlConnection.setConnectTimeout(3000);

        Map<String, String> header = session.getHeaders();
        for (String s : FORWARDED_HEADERS) {
            String v = header.get(s);
            urlConnection.addRequestProperty(s, v);
        }
        addHeaders.forEach(urlConnection::addRequestProperty);

        try {
            urlConnection.connect();
        } catch (IOException e) {
            return ResponseBuilder.httpError(e);
        }
        int code;
        try {
            code = urlConnection.getResponseCode();
        } catch (IOException e) {
            return ResponseBuilder.httpError(e);
        }
        if (code != 200) {
            urlConnection.disconnect();
            return ResponseBuilder.httpError("此魔法链接服务器请求被bing拒绝！请稍后再试。错误代码:" + code, null, false);
        }

        int len = urlConnection.getContentLength();
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(Math.max(len, 0));
        try (InputStream inputStream = urlConnection.getInputStream()) {
            for (int i = 0; i < len; i++) {
                byteArrayOutputStream.write(inputStream.read());
            }
        } catch (FileNotFoundException e) {
            urlConnection.disconnect();
            return ResponseBuilder.httpError("此魔法链接服务器无法正常工作，请求被bing拒绝！", e, false);
        } catch (IOException e) {
            urlConnection.disconnect();
            return ResponseBuilder.httpError(e);
        }
        urlConnection.disconnect();

        ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(byteArrayOutputStream.toByteArray());
        return NanoHTTPD.newFixedLengthResponse(
                NanoHTTPD.Response.Status.OK,
                "application/json",
                byteArrayInputStream,
                len
        );
    }

    /**
     * Proxy a request as an image-related HTML response with same-origin headers.
     */
    public static NanoHTTPD.Response proxyImageRequest(NanoHTTPD.IHTTPSession session, String targetUrl, String referer) {
        HashMap<String, String> headers = new HashMap<>();
        headers.put("sec-fetch-site", "same-origin");
        headers.put("referer", referer);
        NanoHTTPD.Response response = proxyGet(session, targetUrl, headers);
        response.setMimeType("text/html");
        return response;
    }
}
