package com.example.rag.chat.agent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AgentOrderNumberExtractor {

    private static final Pattern ORDER_NO_PATTERN = Pattern.compile(
            "(?:订单号|订单|order)[:：#\\s]*([A-Za-z0-9-]{6,32})|\\b(OD\\d{8,24})\\b",
            Pattern.CASE_INSENSITIVE);

    private AgentOrderNumberExtractor() {
    }

    public static String extract(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher matcher = ORDER_NO_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        String explicit = matcher.group(1);
        if (explicit != null && !explicit.isBlank()) {
            return explicit.trim();
        }
        String standalone = matcher.group(2);
        return standalone == null || standalone.isBlank() ? null : standalone.trim();
    }
}
