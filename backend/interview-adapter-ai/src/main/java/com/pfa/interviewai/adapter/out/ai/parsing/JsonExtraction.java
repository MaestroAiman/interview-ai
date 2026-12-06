package com.pfa.interviewai.adapter.out.ai.parsing;

/** Nettoyage des réponses brutes, recopié du legacy (Ollama : sanitize + extractJson ; Claude : stripCodeFences). */
public final class JsonExtraction {

    private JsonExtraction() {
    }

    public static String sanitize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("(?s)```json\\s*", "").replaceAll("(?s)```\\s*", "").trim();
    }

    /** Premier objet JSON équilibré (accolades hors chaînes), ou le texte tel quel s'il n'y en a pas. */
    public static String extractJson(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        int start = text.indexOf('{');
        if (start == -1) {
            return text;
        }
        int depth = 0;
        boolean inString = false;
        boolean escape = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (escape) {
                escape = false;
                continue;
            }
            if (c == '\\' && inString) {
                escape = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (inString) {
                continue;
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return text.substring(start, i + 1);
                }
            }
        }
        return text.substring(start);
    }

    public static String stripCodeFences(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.strip();
        if (s.startsWith("```")) {
            int firstNewline = s.indexOf('\n');
            if (firstNewline != -1) {
                s = s.substring(firstNewline + 1);
            }
            if (s.endsWith("```")) {
                s = s.substring(0, s.lastIndexOf("```"));
            }
        }
        return s.strip();
    }
}
