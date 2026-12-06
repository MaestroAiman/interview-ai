package com.pfa.interviewai.adapter.in.rest;

import com.pfa.interviewai.domain.exception.AiUnavailableException;
import com.pfa.interviewai.domain.exception.CvRecommendationUnavailableException;
import com.pfa.interviewai.domain.exception.EmailAlreadyRegisteredException;
import com.pfa.interviewai.domain.exception.InvalidCredentialsException;
import com.pfa.interviewai.domain.exception.InvalidCvException;
import com.pfa.interviewai.domain.exception.QuestionNotFoundException;
import com.pfa.interviewai.domain.exception.SelfActionForbiddenException;
import com.pfa.interviewai.domain.exception.SessionAccessDeniedException;
import com.pfa.interviewai.domain.exception.SessionNotFoundException;
import com.pfa.interviewai.domain.exception.SessionNotInProgressException;
import com.pfa.interviewai.domain.exception.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.concurrent.CompletionException;

import static com.pfa.interviewai.adapter.in.rest.RestTestApplication.ADMIN_TOKEN;
import static com.pfa.interviewai.adapter.in.rest.RestTestApplication.USER_TOKEN;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Statuts et corps d'erreur du legacy, endpoint par endpoint (MIGRATION_PLAN.md §4.1 et §6.4). */
class ErrorMappingTest extends RestTestBase {

    private static final String INTERNAL = "Internal server error";

    private ResultActions perform(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(at(request).header("Authorization", bearer(token)));
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return perform(post(CONTEXT + path).contentType(MediaType.APPLICATION_JSON).content(json), USER_TOKEN);
    }

    private static void expect(ResultActions result, int status, String error) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(content().json("{\"error\":\"" + error + "\"}", JsonCompareMode.STRICT));
    }

    // Authentification ---------------------------------------------------------------------------

    @Test
    void register() throws Exception {
        doThrow(new EmailAlreadyRegisteredException()).when(register).register(any());
        expect(postJson("/api/auth/register", "{\"name\":\"A\",\"email\":\"a@x.io\",\"password\":\"p\"}"),
                409, "Email already registered");

        doThrow(new IllegalStateException("firestore down")).when(register).register(any());
        expect(postJson("/api/auth/register", "{\"name\":\"A\",\"email\":\"a@x.io\",\"password\":\"p\"}"),
                500, INTERNAL);
    }

    @Test
    void login() throws Exception {
        doThrow(new InvalidCredentialsException()).when(login).login(any());
        expect(postJson("/api/auth/login", "{\"email\":\"a@x.io\",\"password\":\"bad\"}"), 401, "Invalid credentials");
    }

    @Test
    void malformedJsonIsA400() throws Exception {
        expect(postJson("/api/auth/login", "{not json"), 400, "Malformed JSON request");
    }

    // Profil -------------------------------------------------------------------------------------

    @Test
    void profile() throws Exception {
        doThrow(new UserNotFoundException("u-1")).when(getProfile).getProfile("u-1");
        expect(perform(get(CONTEXT + "/api/profile"), USER_TOKEN), 404, "User not found");

        doThrow(new IllegalStateException("boom")).when(getProfile).getProfile("u-1");
        expect(perform(get(CONTEXT + "/api/profile"), USER_TOKEN), 500, "Internal error");
    }

    @Test
    void profileUpdateValidation() throws Exception {
        expect(perform(put(CONTEXT + "/api/profile").contentType(MediaType.APPLICATION_JSON).content("{}"), USER_TOKEN),
                400, "Le nom est requis");
        expect(perform(put(CONTEXT + "/api/profile"), USER_TOKEN), 400, "Le nom est requis");
        expect(perform(put(CONTEXT + "/api/profile").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "x".repeat(101) + "\"}"), USER_TOKEN),
                400, "Nom trop long (max 100 caractères)");
        verifyNoInteractions(updateProfile);

        perform(put(CONTEXT + "/api/profile").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ana\",\"targetPosition\":\"Dev\"}"), USER_TOKEN)
                .andExpect(status().isOk())
                .andExpect(content().json("{\"message\":\"Profil mis à jour\"}", JsonCompareMode.STRICT));
    }

    // Démarrage de session -----------------------------------------------------------------------

    @Test
    void startValidation() throws Exception {
        expect(postJson("/api/sessions/start", "{\"position\":\"Dev\",\"questionCount\":5}"), 400, "type is required");
        expect(postJson("/api/sessions/start", "{\"type\":\"HR\",\"questionCount\":5}"), 400, "position is required");
        expect(postJson("/api/sessions/start", "{\"type\":\"HR\",\"position\":\"Dev\"}"),
                400, "questionCount must be between 1 and 20");
        expect(postJson("/api/sessions/start", "{\"type\":\"HR\",\"position\":\"Dev\",\"questionCount\":21}"),
                400, "questionCount must be between 1 and 20");
        expect(postJson("/api/sessions/start", "{\"type\":\"sales\",\"position\":\"Dev\",\"questionCount\":5}"),
                400, "No enum constant com.pfa.interviewai.model.enums.InterviewType.SALES");
        expect(postJson("/api/sessions/start",
                        "{\"type\":\"HR\",\"position\":\"Dev\",\"difficulty\":\"expert\",\"questionCount\":5}"),
                400, "No enum constant com.pfa.interviewai.model.enums.Difficulty.EXPERT");
        verifyNoInteractions(startSession);
    }

    @Test
    void startAiUnavailable() throws Exception {
        doThrow(new AiUnavailableException("Claude API call failed: timeout")).when(startSession).start(any());
        expect(postJson("/api/sessions/start", "{\"type\":\"HR\",\"position\":\"Dev\",\"questionCount\":5}"),
                503, "AI service unavailable: Claude API call failed: timeout");
    }

    // Réponse adaptative -------------------------------------------------------------------------

    @Test
    void answerValidation() throws Exception {
        expect(postJson("/api/sessions/s-1/answer", "{\"answerText\":\"x\"}"), 400, "questionId is required");
        expect(postJson("/api/sessions/s-1/answer", "{\"questionId\":\"q\",\"answerText\":\"  \"}"),
                400, "answerText is required");
    }

    @Test
    void answerDomainErrors() throws Exception {
        String body = "{\"questionId\":\"q-1\",\"answerText\":\"x\"}";
        doThrow(new SessionNotFoundException("s-1")).when(submitAnswer).submit(any());
        expect(postJson("/api/sessions/s-1/answer", body), 404, "Session not found: s-1");

        doThrow(new QuestionNotFoundException("q-1")).when(submitAnswer).submit(any());
        expect(postJson("/api/sessions/s-1/answer", body), 404, "Question not found: q-1");

        // 400 et non 403 sur cet endpoint (parité, voir backlog).
        doThrow(new SessionAccessDeniedException("s-1")).when(submitAnswer).submit(any());
        expect(postJson("/api/sessions/s-1/answer", body), 400, "Access denied to session: s-1");

        doThrow(new SessionNotInProgressException("s-1")).when(submitAnswer).submit(any());
        expect(postJson("/api/sessions/s-1/answer", body), 400, "Session is not in progress: s-1");

        // A15 : une erreur d'IA venue d'une tâche parallèle donne aussi 503.
        doThrow(new CompletionException(new AiUnavailableException("Claude API call failed: 529"))).when(submitAnswer).submit(any());
        expect(postJson("/api/sessions/s-1/answer", body), 503, "AI service unavailable: Claude API call failed: 529");
    }

    // Lecture et fin de session, détail d'historique ----------------------------------------------

    @Test
    void readEndpoints() throws Exception {
        doThrow(new SessionAccessDeniedException("s-1")).when(sessionState).getState("u-1", "s-1");
        expect(perform(get(CONTEXT + "/api/sessions/s-1"), USER_TOKEN), 403, "Access denied to session: s-1");

        doThrow(new SessionNotFoundException("s-2")).when(sessionState).getState("u-1", "s-2");
        expect(perform(get(CONTEXT + "/api/sessions/s-2"), USER_TOKEN), 404, "Session not found: s-2");

        doThrow(new SessionNotInProgressException("s-1")).when(endSession).end(eq("u-1"), eq("s-1"), any());
        expect(perform(post(CONTEXT + "/api/sessions/s-1/end"), USER_TOKEN), 400, "Session is not in progress: s-1");

        doThrow(new AiUnavailableException("Claude API call failed: x")).when(endSession).end(eq("u-1"), eq("s-3"), any());
        expect(perform(post(CONTEXT + "/api/sessions/s-3/end"), USER_TOKEN), 503,
                "AI service unavailable: Claude API call failed: x");

        doThrow(new SessionAccessDeniedException("s-1")).when(sessionDetails).getDetails(any(), eq("s-1"));
        expect(perform(get(CONTEXT + "/api/history/s-1/details"), USER_TOKEN), 403, "Access denied to session: s-1");
    }

    @Test
    void classicAnswerReturns500ForAnyError() throws Exception {
        doThrow(new SessionAccessDeniedException("s-1")).when(classicAnswer).submit(any());
        expect(postJson("/api/session/answer", "{\"sessionId\":\"s-1\",\"questionId\":\"q\",\"answerText\":\"x\"}"),
                500, INTERNAL);
    }

    // CV -----------------------------------------------------------------------------------------

    private ResultActions uploadCv(MockMultipartFile file) throws Exception {
        var request = multipart(CONTEXT + "/api/cv/analyze");
        if (file != null) {
            request.file(file);
        }
        return mvc.perform(at(request).header("Authorization", bearer(USER_TOKEN)));
    }

    private static MockMultipartFile pdf(String name, int size) {
        return new MockMultipartFile("file", name, "application/pdf", new byte[size]);
    }

    @Test
    void cvValidation() throws Exception {
        expect(uploadCv(null), 400, "No file uploaded");
        expect(uploadCv(pdf("cv.docx", 10)), 400, "Only PDF files are accepted");
        expect(uploadCv(pdf("cv.pdf", 5 * 1024 * 1024 + 1)), 400, "File too large. Maximum allowed size is 5 MB");
        verifyNoInteractions(analyzeCv);
    }

    @Test
    void cvErrors() throws Exception {
        doThrow(new InvalidCvException(
                "PDF contains no extractable text. Scanned image PDFs are not supported")).when(analyzeCv).analyze(any(), any());
        expect(uploadCv(pdf("cv.pdf", 10)), 400,
                "PDF contains no extractable text. Scanned image PDFs are not supported");

        doThrow(new AiUnavailableException("Ollama server is unreachable")).when(analyzeCv).analyze(any(), any());
        expect(uploadCv(pdf("cv.pdf", 10)), 503, "AI service temporarily unavailable");

        doThrow(new CvRecommendationUnavailableException(new RuntimeException())).when(analyzeCv).analyze(any(), any());
        expect(uploadCv(pdf("cv.pdf", 10)), 502, "CV analysis could not produce a recommendation");
    }

    // Administration -----------------------------------------------------------------------------

    @Test
    void adminErrors() throws Exception {
        doThrow(new EmailAlreadyRegisteredException()).when(manageUsers).createUser(any());
        expect(perform(post(CONTEXT + "/api/admin/users").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"B\",\"email\":\"b@x.io\",\"password\":\"p\"}"), ADMIN_TOKEN),
                409, "Email already registered");

        doThrow(SelfActionForbiddenException.delete()).when(manageUsers).deleteUser("a-1", "a-1");
        expect(perform(delete(CONTEXT + "/api/admin/users/a-1"), ADMIN_TOKEN), 400, "Cannot delete yourself");

        doThrow(SelfActionForbiddenException.demote()).when(manageUsers).demote("a-1", "a-1");
        expect(perform(post(CONTEXT + "/api/admin/users/a-1/demote"), ADMIN_TOKEN), 400, "Cannot demote yourself");

        // A10 : un id inconnu donne 500, comme le legacy.
        doThrow(new UserNotFoundException("nope")).when(manageUsers).updateUser(any());
        expect(perform(put(CONTEXT + "/api/admin/users/nope").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"B\"}"), ADMIN_TOKEN), 500, INTERNAL);
    }

    @Test
    void adminSuccessStatusesAndEmptyBodies() throws Exception {
        perform(post(CONTEXT + "/api/admin/users/u-9/promote"), ADMIN_TOKEN)
                .andExpect(status().isOk())
                .andExpect(content().string(""))
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(
                        result.getResponse().getHeader("Content-Length")).isEqualTo("0"));
        perform(delete(CONTEXT + "/api/admin/users/u-9"), ADMIN_TOKEN).andExpect(status().isNoContent());
        perform(delete(CONTEXT + "/api/admin/sessions/s-9"), ADMIN_TOKEN).andExpect(status().isNoContent());

        when(manageUsers.createUser(any())).thenReturn(new com.pfa.interviewai.domain.model.user.User(
                "u-2", "B", "b@x.io", "h", com.pfa.interviewai.domain.model.user.Role.USER, null, "t"));
        perform(post(CONTEXT + "/api/admin/users").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"B\",\"email\":\"b@x.io\",\"password\":\"p\"}"), ADMIN_TOKEN)
                .andExpect(status().isCreated());
    }

    @Test
    void unknownPathIsA404() throws Exception {
        // Endpoint déclaré par Android mais inexistant (A6) : 404, comme le legacy.
        perform(get(CONTEXT + "/api/session/history"), USER_TOKEN).andExpect(status().isNotFound());
    }
}
