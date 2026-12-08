package com.pfa.interviewai.domain.model.session;

public enum Difficulty {
    JUNIOR("Junior", "Entry level position, 0-2 years experience"),
    MID("Mid-level", "Intermediate position, 2-5 years experience"),
    SENIOR("Senior", "Senior position, 5+ years experience");

    private final String label;
    private final String description;

    Difficulty(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}
