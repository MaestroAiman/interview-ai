package com.pfa.interviewai.application.port.out;

import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.model.ai.QaPair;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.session.SessionSummary;

import java.util.List;

/**
 * Fournisseur d'IA (Claude ou Ollama). Les erreurs de transport lèvent
 * {@code AiUnavailableException} ; une réponse illisible donne le repli du legacy,
 * sauf pour {@link #analyzeCv} qui lève une exception.
 */
public interface AiProvider {

    AiProviderName name();

    /** Modèle configuré (affiché par le contrôle de santé). */
    String model();

    /** URL du serveur pour Ollama, null pour Claude. */
    String endpointUrl();

    List<String> generateQuestions(String type, String position, String difficulty, int count);

    ClassicEvaluation evaluateAnswer(String question, String answerText, String position, String type);

    GeneratedQuestion generateAdaptiveQuestion(String type, String position, AdaptiveLevel level,
                                               List<String> askedQuestions);

    AnswerAnalysis analyzeAnswer(String question, String category, String answerText);

    FeedbackNarrative writeFeedback(String question, String answerText, String category, AnswerAnalysis analysis);

    SessionSummary summarizeSession(List<QaPair> qaPairs);

    /** @throws com.pfa.interviewai.domain.exception.AiNotConfiguredException si la clé manque */
    boolean ping();

    CvRecommendation analyzeCv(String cvText);
}
