package com.pfa.interviewai.adapter.out.ai.fallback;

import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.session.SessionSummary;

import java.util.List;

/** Valeurs de repli du legacy quand une réponse d'IA est inexploitable (identiques pour les deux fournisseurs). */
public final class Fallbacks {

    public static final List<String> QUESTIONS = List.of(
            "Tell me about yourself and your background.",
            "What are your main technical strengths?",
            "Describe a challenging project you worked on.",
            "How do you handle tight deadlines?",
            "Where do you see yourself in 5 years?");

    public static final ClassicEvaluation EVALUATION = new ClassicEvaluation(5f, 5f, 5f, 5f,
            "Answer received.", "Could not analyze response.", "", "Keep practicing!");

    public static final AnswerAnalysis ANALYSIS = new AnswerAnalysis(5f, 5f, 5f, 50f, 50f, 50f, 50f, "mid",
            List.of("Answer received"), List.of("Analysis unavailable"));

    public static final FeedbackNarrative NARRATIVE = new FeedbackNarrative(
            "Answer received and evaluated.", "Detailed feedback unavailable.",
            "Continue practicing structured answers.", "", "same",
            "Answer received.", "Feedback generation failed.", "", "Keep practicing!");

    public static final SessionSummary SUMMARY = new SessionSummary(50f,
            "Session completed. Summary generation encountered an error.",
            List.of("Completed the interview session"), List.of("Continue practicing"), List.of(), "almost_ready");

    /** Repli d'Ollama seulement : Claude lève une exception (anomalie A13, conservée). */
    public static final CvRecommendation CV = new CvRecommendation("HR", "Professional", "MID",
            "Automatic CV analysis was unavailable. Please configure your interview manually.");

    private Fallbacks() {
    }

    public static GeneratedQuestion adaptiveQuestion(AdaptiveLevel level) {
        return new GeneratedQuestion(
                "Tell me about a challenging project you worked on and how you overcame the difficulties.",
                "General", level.promptValue(), 180, List.of("project", "challenge", "solution"));
    }
}
