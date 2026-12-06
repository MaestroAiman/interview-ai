package com.pfa.interviewai.domain.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Copies défensives tolérantes au null (Firestore et les réponses d'IA peuvent omettre une liste). */
public final class Lists {

    private Lists() {
    }

    public static <T> List<T> immutable(List<T> source) {
        if (source == null || source.isEmpty()) {
            return List.of();
        }
        return Collections.unmodifiableList(new ArrayList<>(source));
    }
}
