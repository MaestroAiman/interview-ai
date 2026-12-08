package com.pfa.interviewai.domain.policy;

import java.util.Locale;

/** Formatage « %.1f » indépendant de la locale du serveur (le legacy dépendait de la locale JVM). */
public final class ScoreFormat {

    private ScoreFormat() {
    }

    public static String oneDecimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
