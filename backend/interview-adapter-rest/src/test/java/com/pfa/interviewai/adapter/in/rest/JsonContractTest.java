package com.pfa.interviewai.adapter.in.rest;

import com.pfa.interviewai.application.port.in.AuthResult;
import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase.BenchmarkResult;
import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase.ProviderResult;
import com.pfa.interviewai.application.port.in.CheckAiHealthUseCase.AiHealth;
import com.pfa.interviewai.application.port.in.GetAdminDashboardUseCase.AdminDashboardView;
import com.pfa.interviewai.application.port.in.GetHistoryPageUseCase.HistoryPage;
import com.pfa.interviewai.application.port.in.GetProfileUseCase.ProfileView;
import com.pfa.interviewai.application.port.in.SessionDetailsView;
import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase.StartedSession;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase.AnswerOutcome;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;
import com.pfa.interviewai.domain.policy.ProgressSeries;
import com.pfa.interviewai.domain.policy.UserDashboard;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.json.JsonCompareMode;

import java.util.List;

import static com.pfa.interviewai.adapter.in.rest.RestTestApplication.ADMIN_TOKEN;
import static com.pfa.interviewai.adapter.in.rest.RestTestApplication.USER_TOKEN;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Instantanés JSON du contrat Android (MIGRATION_PLAN.md §4.2) : comparaison stricte, aucun champ manquant
 * ni ajouté (hors ajouts documentés), valeurs null présentes, scores en float.
 */
class JsonContractTest extends RestTestBase {

    static final String QUESTION = """
            {"id":"q-1","sessionId":"s-1","content":"Explain CAP.","order":1,"category":"System Design",
             "aiDifficulty":"intermediate","estimatedDurationSeconds":120,
             "expectedKeywords":["consistency","availability"]}""";

    static final String FEEDBACK = """
            {"id":"f-1","sessionId":"s-1","questionId":"q-1","answerText":"My answer",
             "relevanceScore":7.5,"clarityScore":6.0,"sentimentScore":0.0,"overallScore":7.0,
             "strengths":"Good","improvements":"More depth","suggestedAnswer":"Example","shortComment":"Keep going",
             "depthScore":70.0,"vocabularyScore":65.0,"examplesScore":60.0,"globalScore":70.0,
             "levelAssessment":"mid","keyStrengths":["clarity"],"criticalGaps":["examples"],
             "positivePoints":"Good","improvementPoints":"More depth","concreteAdvice":"Use STAR",
             "exampleAnswer":"Example","nextDifficulty":"same",
             "formattedOverallScore":"7.0","formattedRelevanceScore":"7.5",
             "formattedClarityScore":"6.0","formattedSentimentScore":"0.0"}""";

    static final String SESSION = """
            {"id":"s-1","userId":"u-1","type":"TECHNICAL","position":"Backend","difficulty":"MID",
             "status":"IN_PROGRESS","questionCount":10,"overallScore":0.0,"relevanceAvg":0.0,
             "clarityAvg":0.0,"sentimentAvg":0.0,"startedAt":"2026-12-06T10:00:00Z","endedAt":null,
             "globalAssessment":null,"topStrengths":[],"priorityImprovements":[],
             "recommendedResources":[],"readinessLevel":null,
             "formattedOverallScore":"0.0","formattedRelevanceAvg":"0.0",
             "formattedClarityAvg":"0.0","formattedSentimentAvg":"0.0"}""";

    static final String ANSWER = """
            {"id":"a-1","sessionId":"s-1","questionId":"q-1","text":"My answer",
             "submittedAt":"2026-12-06T10:15:30.123Z"}""";

    static final String SUMMARY = """
            {"overallScore":72.0,"globalAssessment":"Solid","topStrengths":["clarity"],
             "priorityImprovements":["depth"],"recommendedResources":["book"],"readinessLevel":"almost_ready"}""";

    @Test
    void login() throws Exception {
        when(login.login(any())).thenReturn(new AuthResult("jwt", "u-1", "Ana", "USER"));

        mvc.perform(at(post(CONTEXT + "/api/auth/login")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@x.io\",\"password\":\"secret\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"token\":\"jwt\",\"userId\":\"u-1\",\"name\":\"Ana\",\"role\":\"USER\"}",
                        JsonCompareMode.STRICT));
    }

    @Test
    void profileAddsOnlyTheId() throws Exception {
        when(getProfile.getProfile("u-1")).thenReturn(new ProfileView("Ana", "ana@x.io", "", "USER"));

        mvc.perform(at(get(CONTEXT + "/api/profile")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id":"u-1","name":"Ana","email":"ana@x.io","targetPosition":"","role":"USER"}""",
                        JsonCompareMode.STRICT));
    }

    @Test
    void startSession() throws Exception {
        when(startSession.start(any())).thenReturn(new StartedSession("s-1", Fixtures.question()));

        mvc.perform(at(post(CONTEXT + "/api/sessions/start")).header("Authorization", bearer(USER_TOKEN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"technical\",\"position\":\"Backend\",\"questionCount\":10}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"sessionId\":\"s-1\",\"firstQuestion\":" + QUESTION + "}",
                        JsonCompareMode.STRICT));
    }

    @Test
    void answerWithNextQuestion() throws Exception {
        when(submitAnswer.submit(any())).thenReturn(new AnswerOutcome(Fixtures.feedback(), Fixtures.question(), null));

        mvc.perform(at(post(CONTEXT + "/api/sessions/s-1/answer")).header("Authorization", bearer(USER_TOKEN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":\"q-1\",\"answerText\":\"My answer\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"feedback\":" + FEEDBACK + ",\"nextQuestion\":" + QUESTION
                        + ",\"sessionSummary\":null}", JsonCompareMode.STRICT));
    }

    @Test
    void lastAnswerWithSummary() throws Exception {
        when(submitAnswer.submit(any())).thenReturn(new AnswerOutcome(Fixtures.feedback(), null, Fixtures.summary()));

        mvc.perform(at(post(CONTEXT + "/api/sessions/s-1/answer")).header("Authorization", bearer(USER_TOKEN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":\"q-1\",\"answerText\":\"My answer\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"feedback\":" + FEEDBACK + ",\"nextQuestion\":null,\"sessionSummary\":"
                        + SUMMARY + "}", JsonCompareMode.STRICT));
    }

    @Test
    void sessionState() throws Exception {
        when(sessionState.getState("u-1", "s-1")).thenReturn(new SessionDetailsView(Fixtures.session(),
                List.of(Fixtures.question()), List.of(Fixtures.answer()), List.of(Fixtures.feedback())));

        mvc.perform(at(get(CONTEXT + "/api/sessions/s-1")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"session\":" + SESSION + ",\"questions\":[" + QUESTION + "],\"answers\":["
                        + ANSWER + "],\"feedbacks\":[" + FEEDBACK + "],\"totalQuestions\":10,\"answeredCount\":1}",
                        JsonCompareMode.STRICT));
    }

    @Test
    void endSession() throws Exception {
        when(endSession.end(eq("u-1"), eq("s-1"), any())).thenReturn(Fixtures.summary());

        mvc.perform(at(post(CONTEXT + "/api/sessions/s-1/end")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json(SUMMARY, JsonCompareMode.STRICT));
    }

    @Test
    void historyPage() throws Exception {
        when(historyPage.getPage("u-1", 0, 10)).thenReturn(new HistoryPage(0, 10, 21, List.of(Fixtures.session())));

        mvc.perform(at(get(CONTEXT + "/api/history")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"page\":0,\"size\":10,\"totalElements\":21,\"totalPages\":3,\"sessions\":["
                        + SESSION + "]}", JsonCompareMode.STRICT));
    }

    @Test
    void historyDetails() throws Exception {
        when(sessionDetails.getDetails(any(), eq("s-1"))).thenReturn(new SessionDetailsView(Fixtures.session(),
                List.of(Fixtures.question()), List.of(Fixtures.answer()), List.of(Fixtures.feedback())));

        mvc.perform(at(get(CONTEXT + "/api/history/s-1/details")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"session\":" + SESSION + ",\"questions\":[" + QUESTION + "],\"answers\":["
                        + ANSWER + "],\"feedbacks\":[" + FEEDBACK + "]}", JsonCompareMode.STRICT));
    }

    @Test
    void cvAnalysis() throws Exception {
        when(analyzeCv.analyze(any(), any())).thenReturn(new CvRecommendation("TECHNICAL", "Backend", "MID", "Java"));

        mvc.perform(at(multipart(CONTEXT + "/api/cv/analyze")
                        .file(new MockMultipartFile("file", "cv.PDF", "application/pdf", new byte[]{1, 2})))
                        .header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"type":"TECHNICAL","position":"Backend","difficulty":"MID","reasoning":"Java"}""",
                        JsonCompareMode.STRICT));
    }

    @Test
    void healthOkAndUnreachable() throws Exception {
        when(aiHealth.check(any())).thenReturn(
                new AiHealth("ollama", "ok", "ollama API is reachable", 12, "mistral:7b", "http://ollama:11434"));
        mvc.perform(at(get(CONTEXT + "/api/health/ai")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"provider":"ollama","status":"ok","message":"ollama API is reachable","latencyMs":12,
                         "model":"mistral:7b","url":"http://ollama:11434"}""", JsonCompareMode.STRICT));

        when(aiHealth.check(any())).thenReturn(new AiHealth("claude", "unreachable",
                "Claude API ping returned unexpected response", 3, "claude-sonnet-4-6", null));
        mvc.perform(at(get(CONTEXT + "/api/health/ai")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().json("""
                        {"provider":"claude","status":"unreachable",
                         "message":"Claude API ping returned unexpected response","latencyMs":3,
                         "model":"claude-sonnet-4-6","url":null}""", JsonCompareMode.STRICT));
    }

    @Test
    void adminDashboardAndUsers() throws Exception {
        when(adminDashboard.getDashboard()).thenReturn(new AdminDashboardView(3, 1, 1, 7.5f, List.of(Fixtures.session())));
        mvc.perform(at(get(CONTEXT + "/api/admin/dashboard")).header("Authorization", bearer(ADMIN_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"totalUsers":3,"completedCount":1,"inProgressCount":1,"platformAvgScore":7.5,
                         "sessions":[{"id":"s-1","userId":"u-1","position":"Backend","type":"TECHNICAL",
                                      "difficulty":"MID","overallScore":0.0,"status":"IN_PROGRESS",
                                      "startedAt":"2026-12-06T10:00:00Z"}]}""", JsonCompareMode.STRICT));

        when(manageUsers.listUsers()).thenReturn(List.of(
                new User("u-1", "Ana", "ana@x.io", "hash", Role.ADMIN, null, "2026-01-01T00:00:00Z")));
        mvc.perform(at(get(CONTEXT + "/api/admin/users")).header("Authorization", bearer(ADMIN_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":"u-1","name":"Ana","email":"ana@x.io","role":"ADMIN","targetPosition":null,
                          "createdAt":"2026-01-01T00:00:00Z"}]""", JsonCompareMode.STRICT));
    }

    @Test
    void benchmark() throws Exception {
        when(benchmark.benchmark(any())).thenReturn(new BenchmarkResult("generateQuestions",
                "TECHNICAL | Software Engineer | MID | count=3",
                new ProviderResult("claude", 900, null, "error", "Claude API call failed: x"),
                new ProviderResult("ollama", 1200, "[a, b, c]", "success", null)));

        mvc.perform(at(get(CONTEXT + "/api/benchmark/ai")).header("Authorization", bearer(ADMIN_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"operation":"generateQuestions","prompt":"TECHNICAL | Software Engineer | MID | count=3",
                         "claude":{"provider":"claude","latencyMs":900,"response":null,"status":"error",
                                   "error":"Claude API call failed: x"},
                         "ollama":{"provider":"ollama","latencyMs":1200,"response":"[a, b, c]","status":"success",
                                   "error":null}}""", JsonCompareMode.STRICT));
    }

    @Test
    void webDashboardAndProgress() throws Exception {
        var series = new ProgressSeries(List.of("Session 1"), List.of(7.5f));
        when(userDashboard.getDashboard(eq("u-1"), any())).thenReturn(
                new UserDashboard(1, 7.5f, "7.5", "Technical", 2, List.of(Fixtures.session()), series));
        mvc.perform(at(get(CONTEXT + "/api/dashboard")).param("tz", "Europe/London")
                        .header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"totalSessions\":1,\"averageScore\":7.5,\"averageScoreFormatted\":\"7.5\","
                        + "\"bestType\":\"Technical\",\"streakDays\":2,\"recentSessions\":[" + SESSION + "],"
                        + "\"chart\":{\"labels\":[\"Session 1\"],\"scores\":[7.5]}}", JsonCompareMode.STRICT));

        when(progress.getProgress("u-1")).thenReturn(series);
        mvc.perform(at(get(CONTEXT + "/api/progress")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"labels\":[\"Session 1\"],\"scores\":[7.5]}", JsonCompareMode.STRICT));
    }

    @Test
    void historyParametersAreClampedLikeTheLegacy() throws Exception {
        when(historyPage.getPage(eq("u-1"), anyInt(), anyInt())).thenReturn(new HistoryPage(0, 10, 0, List.of()));

        mvc.perform(at(get(CONTEXT + "/api/history")).param("page", "-3").param("size", "500")
                        .header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(historyPage).getPage("u-1", 0, 10);
    }
}
