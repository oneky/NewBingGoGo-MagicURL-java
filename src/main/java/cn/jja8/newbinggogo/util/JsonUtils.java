package cn.jja8.newbinggogo.util;

import java.io.PrintWriter;
import java.io.StringWriter;

public class JsonUtils {

    private JsonUtils() {}

    public static String escapeJsonString(String input) {
        return input
                .replace("\\", "\\\\")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                .replace("\"", "\\\"");
    }

    public static String throwableToString(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw, true));
        return sw.getBuffer().toString();
    }
}
