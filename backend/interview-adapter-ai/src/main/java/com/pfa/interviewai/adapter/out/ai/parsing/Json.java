package com.pfa.interviewai.adapter.out.ai.parsing;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * Lecture des réponses d'IA avec la tolérance de Jackson 2 dont dépendaient les replis du legacy :
 * un champ obligatoire absent lève une exception (donc repli), un nombre écrit en texte est converti.
 */
public final class Json {

    public static final JsonMapper MAPPER = JsonMapper.builder().build();

    private Json() {
    }

    public static JsonNode parse(String text) {
        return MAPPER.readTree(text == null ? "" : text);
    }

    /** Champ obligatoire : son absence fait échouer le parsing, comme le NullPointerException du legacy. */
    public static JsonNode required(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        if (value == null) {
            throw new IllegalArgumentException("Missing field: " + field);
        }
        return value;
    }

    public static String text(JsonNode node) {
        if (node == null || node.isNull()) {
            return node == null ? "" : "null";
        }
        if (node.isString()) {
            return node.stringValue();
        }
        if (node.isContainer()) {
            return "";
        }
        return node.asString();
    }

    public static String text(JsonNode node, String field, String fallback) {
        return node.has(field) ? text(node.get(field)) : fallback;
    }

    public static double number(JsonNode node) {
        if (node == null || node.isNull() || node.isContainer()) {
            return 0d;
        }
        if (node.isNumber()) {
            return node.doubleValue();
        }
        if (node.isBoolean()) {
            return node.booleanValue() ? 1d : 0d;
        }
        try {
            return Double.parseDouble(node.stringValue().trim());
        } catch (NumberFormatException e) {
            return 0d;
        }
    }

    public static float requiredFloat(JsonNode node, String field) {
        return (float) number(required(node, field));
    }

    public static float floatOr(JsonNode node, String field, float fallback) {
        return node.has(field) ? (float) number(node.get(field)) : fallback;
    }

    public static int intOr(JsonNode node, String field, int fallback) {
        return node.has(field) ? (int) number(node.get(field)) : fallback;
    }

    /** Liste de textes si le champ est un tableau, sinon vide. */
    public static List<String> strings(JsonNode node, String field) {
        List<String> out = new ArrayList<>();
        JsonNode array = node.get(field);
        if (array != null && array.isArray()) {
            array.forEach(item -> out.add(text(item)));
        }
        return out;
    }
}
