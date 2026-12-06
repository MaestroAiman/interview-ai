package com.pfa.interviewai.adapter.out.firestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lecture tolérante des champs Firestore, avec les valeurs par défaut du legacy. */
final class Fields {

    private Fields() {
    }

    static String string(Map<String, Object> data, String key) {
        return data.get(key) instanceof String s ? s : null;
    }

    static String string(Map<String, Object> data, String key, String fallback) {
        String value = string(data, key);
        return value != null ? value : fallback;
    }

    static float decimal(Map<String, Object> data, String key) {
        return data.get(key) instanceof Number n ? n.floatValue() : 0f;
    }

    static int integer(Map<String, Object> data, String key, int fallback) {
        return data.get(key) instanceof Number n ? n.intValue() : fallback;
    }

    static List<String> strings(Map<String, Object> data, String key) {
        List<String> out = new ArrayList<>();
        if (data.get(key) instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    out.add(item.toString());
                }
            }
        }
        return out;
    }

    static <E extends Enum<E>> E enumValue(Map<String, Object> data, String key, Class<E> type) {
        String raw = string(data, key);
        if (raw == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String name(Enum<?> value) {
        return value != null ? value.name() : null;
    }
}
