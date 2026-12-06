package com.pfa.interviewai.domain.model.session;

public enum InterviewType {
    TECHNICAL("Technical", "💻"),
    HR("Human Resources", "🤝"),
    DOMAIN("Domain Specific", "📊");

    private final String label;
    private final String icon;

    InterviewType(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String label() {
        return label;
    }

    public String icon() {
        return icon;
    }
}
