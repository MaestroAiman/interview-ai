package com.pfa.interviewai.adapter.in.rest;

import com.pfa.interviewai.application.port.in.AuthResult;
import com.pfa.interviewai.application.port.in.GetProfileUseCase.ProfileView;
import io.micrometer.core.instrument.Counter;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Map;
import java.util.Set;

import static com.pfa.interviewai.adapter.in.rest.RestTestApplication.ADMIN_TOKEN;
import static com.pfa.interviewai.adapter.in.rest.RestTestApplication.METRICS_TOKEN;
import static com.pfa.interviewai.adapter.in.rest.RestTestApplication.USER_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Règles d'accès et réponses 401/403 du legacy chemin par chemin (un 401 déconnecte Android), cookie du web,
 * contrôle CSRF par en-tête et /api/metrics.
 */
class SecurityTest extends RestTestBase {

    private static final String EXPIRED = "expired-or-forged";

    @Autowired
    private RequestMappingHandlerMapping mappings;

    @Autowired
    private PrometheusMeterRegistry prometheus;

    private static void emptyBody(MvcResult result) throws Exception {
        assertThat(result.getResponse().getContentAsString()).isEmpty();
    }

    @Test
    void unauthenticatedResponsesFollowTheLegacyPerPath() throws Exception {
        mvc.perform(at(get(CONTEXT + "/api/profile")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"error\":\"Unauthorized\"}", JsonCompareMode.STRICT));
        mvc.perform(at(post(CONTEXT + "/api/cv/analyze")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"error\":\"Authentication required\"}", JsonCompareMode.STRICT));
        mvc.perform(at(get(CONTEXT + "/api/history")))
                .andExpect(status().isUnauthorized())
                .andDo(SecurityTest::emptyBody);
        mvc.perform(at(get(CONTEXT + "/api/health/ai")).header("Authorization", bearer(EXPIRED)))
                .andExpect(status().isUnauthorized())
                .andDo(SecurityTest::emptyBody);
    }

    /** A12 : jamais de 401 sur l'administration, même sans jeton ou avec un jeton expiré. */
    @Test
    void adminEndpointsAnswer403WithoutBody() throws Exception {
        for (String token : new String[]{null, EXPIRED, USER_TOKEN}) {
            var request = at(get(CONTEXT + "/api/admin/users"));
            if (token != null) {
                request.header("Authorization", bearer(token));
            }
            mvc.perform(request).andExpect(status().isForbidden()).andDo(SecurityTest::emptyBody);
        }
        mvc.perform(at(get(CONTEXT + "/api/benchmark/ai")).header("Authorization", bearer(USER_TOKEN)))
                .andExpect(status().isForbidden())
                .andExpect(content().json("{\"error\":\"ADMIN role required\"}", JsonCompareMode.STRICT));
    }

    @Test
    void publicEndpointsNeedNoToken() throws Exception {
        when(login.login(any())).thenReturn(new AuthResult("jwt", "u-1", "Ana", "USER"));
        mvc.perform(at(post(CONTEXT + "/api/auth/login")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@x.io\",\"password\":\"p\"}"))
                .andExpect(status().isOk());
        mvc.perform(at(post(CONTEXT + "/api/auth/logout"))).andExpect(status().isOk());
        // Chemin inconnu sans jeton : 404 (et non 401).
        mvc.perform(at(get(CONTEXT + "/api/session/start"))).andExpect(status().isNotFound());
    }

    /** Garde-fou : tout endpoint ajouté doit être couvert par une règle d'accès (jamais public par oubli). */
    @Test
    void everyMappedEndpointRequiresAuthenticationExceptPublicOnes() throws Exception {
        Set<String> publicPaths = Set.of("/api/auth/register", "/api/auth/login", "/api/auth/logout", "/api/metrics");
        int checked = 0;
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : mappings.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            if (!entry.getValue().getBeanType().getPackageName().startsWith("com.pfa.interviewai")) {
                continue;
            }
            for (String pattern : info.getPatternValues()) {
                if (publicPaths.contains(pattern)) {
                    continue;
                }
                String path = pattern.replaceAll("\\{[^}]+}", "x");
                for (var method : info.getMethodsCondition().getMethods()) {
                    int status = mvc.perform(at(request(HttpMethod.valueOf(method.name()), CONTEXT + path)))
                            .andReturn().getResponse().getStatus();
                    assertThat(status).as("%s %s", method, path).isIn(401, 403);
                    checked++;
                }
            }
        }
        assertThat(checked).isGreaterThanOrEqualTo(22);
    }

    // Cookie du web (ADR-07) ---------------------------------------------------------------------

    @Test
    void loginSetsTheHttpOnlyCookieAndLogoutClearsIt() throws Exception {
        when(login.login(any())).thenReturn(new AuthResult("jwt-value", "u-1", "Ana", "USER"));

        String setCookie = mvc.perform(at(post(CONTEXT + "/api/auth/login")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@x.io\",\"password\":\"p\"}"))
                .andReturn().getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).contains("interview_jwt=jwt-value", "Path=/interview-ai", "Max-Age=86400",
                "HttpOnly", "SameSite=Strict").doesNotContain("Secure");

        mvc.perform(at(post(CONTEXT + "/api/auth/logout")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Length", "0"))
                .andExpect(result -> assertThat(result.getResponse().getHeader("Set-Cookie"))
                        .contains("interview_jwt=", "Max-Age=0"));
    }

    @Test
    void registerDoesNotSetACookie() throws Exception {
        when(register.register(any())).thenReturn(new AuthResult("jwt", "u-1", "Ana", "USER"));
        mvc.perform(at(post(CONTEXT + "/api/auth/register")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ana\",\"email\":\"a@x.io\",\"password\":\"p\"}"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void cookieAuthenticatesReadsAndBearerTakesPrecedence() throws Exception {
        when(getProfile.getProfile(any())).thenReturn(new ProfileView("Ana", "a@x.io", "", "USER"));

        mvc.perform(at(get(CONTEXT + "/api/profile")).cookie(new Cookie("interview_jwt", USER_TOKEN)))
                .andExpect(status().isOk());
        verify(getProfile).getProfile("u-1");

        // En-tête Bearer prioritaire sur le cookie (ADR-05).
        mvc.perform(at(get(CONTEXT + "/api/profile")).cookie(new Cookie("interview_jwt", USER_TOKEN))
                        .header("Authorization", bearer(ADMIN_TOKEN)))
                .andExpect(status().isOk());
        verify(getProfile).getProfile("a-1");
    }

    @Test
    void cookieAuthenticatedWritesRequireTheXRequestedWithHeader() throws Exception {
        String body = "{\"name\":\"Ana\"}";
        mvc.perform(at(put(CONTEXT + "/api/profile")).cookie(new Cookie("interview_jwt", USER_TOKEN))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(content().json("{\"error\":\"Missing X-Requested-With header\"}", JsonCompareMode.STRICT));

        mvc.perform(at(put(CONTEXT + "/api/profile")).cookie(new Cookie("interview_jwt", USER_TOKEN))
                        .header("X-Requested-With", "XMLHttpRequest")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        // Android (Bearer) n'envoie pas cet en-tête et n'est pas concerné.
        mvc.perform(at(put(CONTEXT + "/api/profile")).header("Authorization", bearer(USER_TOKEN))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void cookieAuthenticatesAdminEndpointsToo() throws Exception {
        mvc.perform(at(get(CONTEXT + "/api/admin/users")).cookie(new Cookie("interview_jwt", ADMIN_TOKEN)))
                .andExpect(status().isOk());
    }

    // Métriques ----------------------------------------------------------------------------------

    @Test
    void metricsAcceptTheStaticTokenOrAnAdminJwt() throws Exception {
        Counter.builder("ai.requests").tags("provider", "ollama", "operation", "ping", "status", "success")
                .register(prometheus).increment();

        mvc.perform(at(get(CONTEXT + "/api/metrics")).header("Authorization", bearer(METRICS_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/plain; version=0.0.4; charset=utf-8"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "ai_requests_total{operation=\"ping\",provider=\"ollama\",status=\"success\"} 1.0")));
        mvc.perform(at(get(CONTEXT + "/api/metrics")).header("Authorization", bearer(ADMIN_TOKEN)))
                .andExpect(status().isOk());

        for (String token : new String[]{USER_TOKEN, "wrong"}) {
            mvc.perform(at(get(CONTEXT + "/api/metrics")).header("Authorization", bearer(token)))
                    .andExpect(status().isUnauthorized())
                    .andDo(SecurityTest::emptyBody);
        }
        mvc.perform(at(get(CONTEXT + "/api/metrics"))).andExpect(status().isUnauthorized());
    }
}
