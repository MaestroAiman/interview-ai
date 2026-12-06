package com.pfa.interviewai.domain.model.ai;

public enum AdaptiveLevel {
    BEGINNER, INTERMEDIATE, ADVANCED;

    /** Valeur passée telle quelle au prompt (« beginner », « intermediate », « advanced »). */
    public String promptValue() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
