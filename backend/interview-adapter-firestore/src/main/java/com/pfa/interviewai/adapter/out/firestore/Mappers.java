package com.pfa.interviewai.adapter.out.firestore;

import com.pfa.interviewai.domain.model.answer.Answer;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.Difficulty;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.session.SessionStatus;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;

import java.util.HashMap;
import java.util.Map;

import static com.pfa.interviewai.adapter.out.firestore.Fields.decimal;
import static com.pfa.interviewai.adapter.out.firestore.Fields.enumValue;
import static com.pfa.interviewai.adapter.out.firestore.Fields.integer;
import static com.pfa.interviewai.adapter.out.firestore.Fields.name;
import static com.pfa.interviewai.adapter.out.firestore.Fields.string;
import static com.pfa.interviewai.adapter.out.firestore.Fields.strings;

/**
 * Conversions domaine ↔ documents, avec exactement les noms de champs et les valeurs par défaut
 * du legacy (MIGRATION_PLAN.md §3.3), pour lire et écrire la même base sans migration.
 */
final class Mappers {

    private Mappers() {
    }

    // users ------------------------------------------------------------------------------------

    static Map<String, Object> toMap(User u) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", u.name());
        map.put("email", u.email());
        map.put("passwordHash", u.passwordHash());
        map.put("role", u.role().name());
        map.put("targetPosition", u.targetPosition());
        map.put("createdAt", u.createdAt());
        return map;
    }

    static User user(String id, Map<String, Object> d) {
        return new User(id, string(d, "name"), string(d, "email"), string(d, "passwordHash"),
                Role.normalize(string(d, "role")), string(d, "targetPosition"), string(d, "createdAt"));
    }

    // sessions ---------------------------------------------------------------------------------

    static Map<String, Object> toMap(InterviewSession s) {
        Map<String, Object> map = new HashMap<>();
        map.put("userId", s.userId());
        map.put("type", name(s.type()));
        map.put("position", s.position());
        map.put("difficulty", name(s.difficulty()));
        map.put("status", name(s.status()));
        map.put("questionCount", s.questionCount());
        map.put("overallScore", s.overallScore());
        map.put("relevanceAvg", s.relevanceAvg());
        map.put("clarityAvg", s.clarityAvg());
        map.put("sentimentAvg", s.sentimentAvg());
        map.put("startedAt", s.startedAt());
        map.put("endedAt", s.endedAt());
        map.put("globalAssessment", s.globalAssessment());
        map.put("topStrengths", s.topStrengths());
        map.put("priorityImprovements", s.priorityImprovements());
        map.put("recommendedResources", s.recommendedResources());
        map.put("readinessLevel", s.readinessLevel());
        return map;
    }

    static InterviewSession session(String id, Map<String, Object> d) {
        return new InterviewSession(id, string(d, "userId"),
                enumValue(d, "type", InterviewType.class),
                string(d, "position"),
                enumValue(d, "difficulty", Difficulty.class),
                enumValue(d, "status", SessionStatus.class),
                integer(d, "questionCount", 0),
                decimal(d, "overallScore"), decimal(d, "relevanceAvg"), decimal(d, "clarityAvg"),
                decimal(d, "sentimentAvg"),
                string(d, "startedAt"), string(d, "endedAt"), string(d, "globalAssessment"),
                strings(d, "topStrengths"), strings(d, "priorityImprovements"), strings(d, "recommendedResources"),
                string(d, "readinessLevel"));
    }

    // questions (sous-collection sessions/{id}/questions) --------------------------------------

    static Map<String, Object> toMap(Question q) {
        Map<String, Object> map = new HashMap<>();
        map.put("content", q.content());
        map.put("order", q.order());
        map.put("sessionId", q.sessionId());
        map.put("category", q.category());
        map.put("aiDifficulty", q.aiDifficulty());
        map.put("estimatedDurationSeconds", q.estimatedDurationSeconds());
        map.put("expectedKeywords", q.expectedKeywords());
        return map;
    }

    static Question question(String id, String sessionId, Map<String, Object> d) {
        return new Question(id, sessionId, string(d, "content"), integer(d, "order", 0), string(d, "category"),
                string(d, "aiDifficulty"), integer(d, "estimatedDurationSeconds", 120),
                strings(d, "expectedKeywords"));
    }

    // answers ----------------------------------------------------------------------------------

    static Map<String, Object> toMap(Answer a) {
        Map<String, Object> map = new HashMap<>();
        map.put("sessionId", a.sessionId());
        map.put("questionId", a.questionId());
        map.put("text", a.text());
        map.put("submittedAt", a.submittedAt());
        return map;
    }

    static Answer answer(String id, Map<String, Object> d) {
        return new Answer(id, string(d, "sessionId"), string(d, "questionId"), string(d, "text"),
                string(d, "submittedAt"));
    }

    // feedback ---------------------------------------------------------------------------------

    static Map<String, Object> toMap(Feedback f) {
        Map<String, Object> map = new HashMap<>();
        map.put("sessionId", f.sessionId());
        map.put("questionId", f.questionId());
        map.put("answerText", f.answerText());
        map.put("relevanceScore", f.relevanceScore());
        map.put("clarityScore", f.clarityScore());
        map.put("sentimentScore", f.sentimentScore());
        map.put("overallScore", f.overallScore());
        map.put("strengths", f.strengths());
        map.put("improvements", f.improvements());
        map.put("suggestedAnswer", f.suggestedAnswer());
        map.put("shortComment", f.shortComment());
        map.put("depthScore", f.depthScore());
        map.put("vocabularyScore", f.vocabularyScore());
        map.put("examplesScore", f.examplesScore());
        map.put("globalScore", f.globalScore());
        map.put("levelAssessment", f.levelAssessment());
        map.put("keyStrengths", f.keyStrengths());
        map.put("criticalGaps", f.criticalGaps());
        map.put("positivePoints", f.positivePoints());
        map.put("improvementPoints", f.improvementPoints());
        map.put("concreteAdvice", f.concreteAdvice());
        map.put("exampleAnswer", f.exampleAnswer());
        map.put("nextDifficulty", f.nextDifficulty());
        return map;
    }

    /** À la lecture, le legacy remplace les textes absents par "" et nextDifficulty par "same". */
    static Feedback feedback(String id, Map<String, Object> d) {
        return new Feedback(id, string(d, "sessionId"), string(d, "questionId"), string(d, "answerText"),
                decimal(d, "relevanceScore"), decimal(d, "clarityScore"), decimal(d, "sentimentScore"),
                decimal(d, "overallScore"),
                string(d, "strengths", ""), string(d, "improvements", ""), string(d, "suggestedAnswer", ""),
                string(d, "shortComment", ""),
                decimal(d, "depthScore"), decimal(d, "vocabularyScore"), decimal(d, "examplesScore"),
                decimal(d, "globalScore"),
                string(d, "levelAssessment", ""), strings(d, "keyStrengths"), strings(d, "criticalGaps"),
                string(d, "positivePoints", ""), string(d, "improvementPoints", ""),
                string(d, "concreteAdvice", ""), string(d, "exampleAnswer", ""),
                string(d, "nextDifficulty", "same"));
    }
}
