package com.pfa.interviewai.adapter.out.firestore;

import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.session.InterviewSession;
import com.pfa.interviewai.domain.model.session.InterviewType;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MappersTest {

    @Test
    void userRoleIsNormalizedOnRead() {
        User u = Mappers.user("u1", Map.of("email", "a@x.io", "role", " admin "));
        assertThat(u.role()).isEqualTo(Role.ADMIN);
        assertThat(Mappers.user("u2", Map.of()).role()).isEqualTo(Role.USER);
        assertThat(Mappers.toMap(u)).containsEntry("role", "ADMIN").containsKeys("name", "passwordHash",
                "targetPosition", "createdAt");
    }

    @Test
    void sessionReadsFirestoreNumberTypesAndMissingFields() {
        // Firestore renvoie Long pour les entiers et Double pour les décimaux.
        InterviewSession s = Mappers.session("s1", Map.of("type", "HR", "status", "COMPLETED",
                "questionCount", 5L, "overallScore", 7.5d, "startedAt", "2026-01-01T00:00:00Z"));
        assertThat(s.type()).isEqualTo(InterviewType.HR);
        assertThat(s.questionCount()).isEqualTo(5);
        assertThat(s.overallScore()).isEqualTo(7.5f);
        assertThat(s.relevanceAvg()).isZero();
        assertThat(s.topStrengths()).isEmpty();
        assertThat(s.difficulty()).isNull();
        assertThat(Mappers.session("s2", Map.of("type", "UNKNOWN")).type()).isNull();
    }

    @Test
    void sessionWritesLegacyFieldNames() {
        InterviewSession s = Mappers.session("s1", Map.of("type", "TECHNICAL", "difficulty", "MID",
                "status", "IN_PROGRESS"));
        assertThat(Mappers.toMap(s)).containsOnlyKeys("userId", "type", "position", "difficulty", "status",
                "questionCount", "overallScore", "relevanceAvg", "clarityAvg", "sentimentAvg", "startedAt",
                "endedAt", "globalAssessment", "topStrengths", "priorityImprovements", "recommendedResources",
                "readinessLevel");
    }

    @Test
    void questionDurationDefaultsTo120() {
        var q = Mappers.question("q1", "s1", Map.of("content", "Why?", "order", 2L));
        assertThat(q.order()).isEqualTo(2);
        assertThat(q.estimatedDurationSeconds()).isEqualTo(120);
        assertThat(q.expectedKeywords()).isEmpty();
        assertThat(Mappers.toMap(q)).containsEntry("sessionId", "s1").containsEntry("order", 2);
    }

    @Test
    void feedbackReadAppliesLegacyDefaults() {
        Feedback f = Mappers.feedback("f1", Map.of("sessionId", "s1", "globalScore", 80L));
        assertThat(f.globalScore()).isEqualTo(80f);
        assertThat(f.strengths()).isEmpty();
        assertThat(f.levelAssessment()).isEmpty();
        assertThat(f.nextDifficulty()).isEqualTo("same");
        assertThat(f.keyStrengths()).isEmpty();
    }

    @Test
    void feedbackWritesAll23Fields() {
        Feedback f = Feedback.fromClassic("f1", "s1", "q1", "a",
                new ClassicEvaluation(1, 2, 3, 4, "s", "i", "sa", "sc"));
        Map<String, Object> map = Mappers.toMap(f);
        assertThat(map).hasSize(23).containsEntry("sentimentScore", 3f).containsEntry("keyStrengths", List.of());
    }
}
