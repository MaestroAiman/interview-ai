package com.pfa.interviewai.bootstrap;

import com.pfa.interviewai.application.port.out.UserRepository;
import com.pfa.interviewai.domain.model.user.Role;
import com.sun.net.httpserver.HttpServer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.gcloud.FirestoreEmulatorContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Bout en bout (MIGRATION_PLAN.md §9.1) : vrai serveur Tomcat sous /interview-ai, émulateur Firestore
 * (Testcontainers, ignoré sans Docker) et faux Ollama déterministe. Parcours Android complet, web par
 * cookie, administration et métriques.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiEndToEndIT {

    private static final DockerImageName EMULATOR =
            DockerImageName.parse("gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators");
    private static final String METRICS_TOKEN = "e2e-metrics-token";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    static FirestoreEmulatorContainer emulator;
    static String emulatorHost;
    static HttpServer fakeOllama;
    static final AtomicInteger questionCounter = new AtomicInteger();

    @LocalServerPort
    int port;

    @Autowired
    UserRepository users;

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeAll
    static void infrastructure() throws Exception {
        emulatorHost = System.getenv("FIRESTORE_EMULATOR_HOST");
        if (emulatorHost == null || emulatorHost.isBlank()) {
            assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker indisponible");
            emulator = new FirestoreEmulatorContainer(EMULATOR);
            emulator.start();
            emulatorHost = emulator.getEmulatorEndpoint();
        }
        fakeOllama = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakeOllama.createContext("/api/chat", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = JSON.writeValueAsBytes(Map.of("message", Map.of("content", ollamaAnswer(request))));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        fakeOllama.start();
    }

    @AfterAll
    static void stop() {
        if (fakeOllama != null) {
            fakeOllama.stop(0);
        }
        if (emulator != null) {
            emulator.stop();
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("interview.firebase.emulator-host", () -> emulatorHost);
        registry.add("interview.firebase.project-id", () -> "demo-interview-ai");
        registry.add("interview.ai.default-provider", () -> "ollama");
        registry.add("interview.ai.ollama.url", () -> "http://127.0.0.1:" + fakeOllama.getAddress().getPort());
        registry.add("interview.security.jwt.secret", () -> "dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQ=");
        registry.add("interview.security.metrics-token", () -> METRICS_TOKEN);
    }

    /** Réponse d'Ollama selon l'opération, reconnue à une phrase de son prompt. */
    private static String ollamaAnswer(String request) {
        if (request.contains("Respond with:")) {
            return "{\"status\":\"ok\"}";
        }
        if (request.contains("Generate ONE interview question")) {
            return "{\"question\":\"Question " + questionCounter.incrementAndGet() + "?\",\"category\":\"Design\","
                    + "\"difficulty\":\"intermediate\",\"estimated_duration_seconds\":90,"
                    + "\"expected_keywords\":[\"cache\"]}";
        }
        if (request.contains("Analyze this interview answer objectively")) {
            return "{\"scores\":{\"relevance\":80,\"clarity\":70,\"depth\":60,\"vocabulary\":75,\"examples\":50},"
                    + "\"global_score\":72,\"level_assessment\":\"mid\",\"key_strengths\":[\"structure\"],"
                    + "\"critical_gaps\":[\"metrics\"]}";
        }
        if (request.contains("Generate specific, constructive interview feedback")) {
            return "{\"positive_points\":\"Clear\",\"improvement_points\":\"Add numbers\","
                    + "\"concrete_advice\":\"Use STAR\",\"example_answer\":\"I would...\",\"next_difficulty\":\"same\"}";
        }
        if (request.contains("interview session summary")) {
            return "{\"overall_score\":70,\"global_assessment\":\"Solid\",\"top_strengths\":[\"clarity\"],"
                    + "\"priority_improvements\":[\"depth\"],\"recommended_resources\":[\"DDIA\"],"
                    + "\"readiness_level\":\"almost_ready\"}";
        }
        if (request.contains("expert recruiter")) {
            return "{\"type\":\"TECHNICAL\",\"position\":\"Backend Engineer\",\"difficulty\":\"SENIOR\","
                    + "\"reasoning\":\"Ten years of Java\"}";
        }
        return "{}";
    }

    // Client HTTP --------------------------------------------------------------------------------

    record Res(HttpResponse<String> raw) {
        int status() {
            return raw.statusCode();
        }

        JsonNode json() {
            return JSON.readTree(raw.body());
        }

        String header(String name) {
            return raw.headers().firstValue(name).orElse(null);
        }
    }

    private Res call(String method, String path, String token, String json, Map<String, String> headers)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/interview-ai/api" + path));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        headers.forEach(builder::header);
        if (json != null) {
            builder.header("Content-Type", "application/json");
        }
        builder.method(method, json != null ? HttpRequest.BodyPublishers.ofString(json)
                : HttpRequest.BodyPublishers.noBody());
        return new Res(http.send(builder.build(), HttpResponse.BodyHandlers.ofString()));
    }

    private Res call(String method, String path, String token, String json) throws Exception {
        return call(method, path, token, json, Map.of());
    }

    private static String email() {
        return "e2e-" + UUID.randomUUID() + "@x.io";
    }

    /** Inscrit puis connecte un utilisateur ; renvoie {userId, token}. */
    private String[] signUp(String email) throws Exception {
        Res registered = call("POST", "/auth/register", null,
                "{\"name\":\"Ana\",\"email\":\"" + email + "\",\"password\":\"s3cret!\"}");
        assertThat(registered.status()).isEqualTo(200);
        Res logged = call("POST", "/auth/login", null, "{\"email\":\"" + email + "\",\"password\":\"s3cret!\"}");
        assertThat(logged.status()).isEqualTo(200);
        return new String[]{logged.json().get("userId").asString(), logged.json().get("token").asString()};
    }

    // Scénarios ----------------------------------------------------------------------------------

    @Test
    void androidAdaptiveInterviewFromStartToSummary() throws Exception {
        String email = email();
        String token = signUp(email)[1];
        Map<String, String> ollama = Map.of("X-AI-Provider", "ollama");

        assertThat(call("POST", "/auth/register", null,
                "{\"name\":\"Ana\",\"email\":\"" + email + "\",\"password\":\"x\"}").status()).isEqualTo(409);
        assertThat(call("POST", "/auth/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"wrong\"}").status()).isEqualTo(401);
        assertThat(call("GET", "/profile", token, null).json().get("email").asString()).isEqualTo(email);

        Res started = call("POST", "/sessions/start", token,
                "{\"type\":\"technical\",\"position\":\"Backend\",\"difficulty\":\"MID\",\"questionCount\":2}", ollama);
        assertThat(started.status()).isEqualTo(200);
        String sessionId = started.json().get("sessionId").asString();
        JsonNode first = started.json().get("firstQuestion");
        assertThat(first.get("order").asInt()).isEqualTo(1);
        assertThat(first.get("category").asString()).isEqualTo("Design");

        String answer1 = "{\"questionId\":\"" + first.get("id").asString() + "\",\"answerText\":\"I would cache.\"}";
        Res r1 = call("POST", "/sessions/" + sessionId + "/answer", token, answer1, ollama);
        assertThat(r1.status()).isEqualTo(200);
        JsonNode feedback = r1.json().get("feedback");
        assertThat(feedback.get("relevanceScore").asDouble()).isEqualTo(8.0);
        assertThat(feedback.get("globalScore").asDouble()).isEqualTo(72.0);
        assertThat(feedback.get("formattedOverallScore").asString()).isEqualTo("7.2");
        assertThat(r1.json().get("sessionSummary").isNull()).isTrue();
        JsonNode second = r1.json().get("nextQuestion");
        assertThat(second.get("order").asInt()).isEqualTo(2);

        // Double envoi : même feedback, même question suivante, sans nouvel appel à l'IA.
        Res replay = call("POST", "/sessions/" + sessionId + "/answer", token, answer1, ollama);
        assertThat(replay.json().get("feedback").get("id").asString()).isEqualTo(feedback.get("id").asString());
        assertThat(replay.json().get("nextQuestion").get("id").asString()).isEqualTo(second.get("id").asString());

        Res r2 = call("POST", "/sessions/" + sessionId + "/answer", token,
                "{\"questionId\":\"" + second.get("id").asString() + "\",\"answerText\":\"Sharding.\"}", ollama);
        assertThat(r2.status()).isEqualTo(200);
        assertThat(r2.json().get("nextQuestion").isNull()).isTrue();
        assertThat(r2.json().get("sessionSummary").get("overallScore").asDouble()).isEqualTo(72.0);
        assertThat(r2.json().get("sessionSummary").get("readinessLevel").asString()).isEqualTo("almost_ready");

        JsonNode state = call("GET", "/sessions/" + sessionId, token, null).json();
        assertThat(state.get("session").get("status").asString()).isEqualTo("COMPLETED");
        assertThat(state.get("session").get("formattedOverallScore").asString()).isEqualTo("7.2");
        assertThat(state.get("answeredCount").asInt()).isEqualTo(2);
        assertThat(state.get("totalQuestions").asInt()).isEqualTo(2);
        assertThat(state.get("answers")).hasSize(2);

        Res ended = call("POST", "/sessions/" + sessionId + "/end", token, null);
        assertThat(ended.status()).isEqualTo(400);
        assertThat(ended.json().get("error").asString()).isEqualTo("Session is not in progress: " + sessionId);

        JsonNode history = call("GET", "/history", token, null).json();
        assertThat(history.get("totalElements").asLong()).isEqualTo(1);
        assertThat(history.get("size").asInt()).isEqualTo(10);
        assertThat(call("GET", "/history/" + sessionId + "/details", token, null).json().get("feedbacks")).hasSize(2);

        JsonNode dashboard = call("GET", "/dashboard?tz=Europe/Paris", token, null).json();
        assertThat(dashboard.get("totalSessions").asInt()).isEqualTo(1);
        assertThat(dashboard.get("bestType").asString()).isEqualTo("Technical");
        assertThat(dashboard.get("streakDays").asInt()).isEqualTo(1);
        assertThat(call("GET", "/progress", token, null).json().get("labels").get(0).asString()).isEqualTo("Session 1");

        // Un autre utilisateur ne peut ni lire ni répondre (403 en lecture, 400 sur /answer : parité).
        String intruder = signUp(email())[1];
        assertThat(call("GET", "/sessions/" + sessionId, intruder, null).status()).isEqualTo(403);
        assertThat(call("GET", "/history/" + sessionId + "/details", intruder, null).status()).isEqualTo(403);
        assertThat(call("POST", "/sessions/" + sessionId + "/answer", intruder, answer1).status()).isEqualTo(400);
        assertThat(call("GET", "/sessions/unknown", token, null).status()).isEqualTo(404);
    }

    @Test
    void cvAnalysisAndAiHealth() throws Exception {
        String token = signUp(email())[1];

        String boundary = "----e2e" + UUID.randomUUID();
        byte[] multipart = multipart(boundary, "cv.pdf", pdf("Senior Java developer with ten years of experience "
                + "building distributed systems, Spring Boot services and Kafka pipelines in production."));
        HttpResponse<String> cv = http.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/interview-ai/api/cv/analyze"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(multipart))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(cv.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(cv.body()).get("difficulty").asString()).isEqualTo("SENIOR");

        Res health = call("GET", "/health/ai", token, null);
        assertThat(health.status()).isEqualTo(200);
        assertThat(health.json().get("provider").asString()).isEqualTo("ollama");
        assertThat(health.json().get("status").asString()).isEqualTo("ok");
    }

    @Test
    void webCookieFlow() throws Exception {
        String email = email();
        signUp(email);
        Res login = call("POST", "/auth/login", null, "{\"email\":\"" + email + "\",\"password\":\"s3cret!\"}");
        String setCookie = login.header("Set-Cookie");
        assertThat(setCookie).contains("HttpOnly", "SameSite=Strict", "Path=/interview-ai");
        String cookie = setCookie.substring(0, setCookie.indexOf(';'));

        assertThat(call("GET", "/profile", null, null, Map.of("Cookie", cookie)).status()).isEqualTo(200);
        String update = "{\"name\":\"Ana B\",\"targetPosition\":\"Staff\"}";
        assertThat(call("PUT", "/profile", null, update, Map.of("Cookie", cookie)).status()).isEqualTo(403);
        Res updated = call("PUT", "/profile", null, update,
                Map.of("Cookie", cookie, "X-Requested-With", "XMLHttpRequest"));
        assertThat(updated.json().get("message").asString()).isEqualTo("Profil mis à jour");

        Res logout = call("POST", "/auth/logout", null, null, Map.of("X-Requested-With", "XMLHttpRequest"));
        assertThat(logout.status()).isEqualTo(200);
        assertThat(logout.header("Content-Length")).isEqualTo("0");
        assertThat(logout.header("Set-Cookie")).contains("Max-Age=0");
    }

    @Test
    void administrationAndMetrics() throws Exception {
        String[] admin = signUp(email());
        // Pas d'endpoint pour créer le premier admin : on le promeut directement dans la base.
        users.update(users.findById(admin[0]).orElseThrow().withRole(Role.ADMIN));
        Res relog = call("POST", "/auth/login", null, "{\"email\":\""
                + users.findById(admin[0]).orElseThrow().email() + "\",\"password\":\"s3cret!\"}");
        String adminToken = relog.json().get("token").asString();
        assertThat(relog.json().get("role").asString()).isEqualTo("ADMIN");

        // Jeton USER (émis avant la promotion), absent ou faux : 403 sans corps, jamais 401 (A12).
        for (String token : new String[]{admin[1], null, "forged"}) {
            Res denied = call("GET", "/admin/dashboard", token, null);
            assertThat(denied.status()).isEqualTo(403);
            assertThat(denied.raw().body()).isEmpty();
        }

        assertThat(call("GET", "/admin/dashboard", adminToken, null).json().get("totalUsers").asInt())
                .isGreaterThanOrEqualTo(1);
        String newEmail = email();
        Res created = call("POST", "/admin/users", adminToken, "{\"name\":\"Bob\",\"email\":\"" + newEmail
                + "\",\"password\":\"pw\",\"role\":\"user\",\"targetPosition\":\"QA\"}");
        assertThat(created.status()).isEqualTo(201);
        String bobId = created.json().get("id").asString();
        assertThat(call("POST", "/admin/users", adminToken, "{\"name\":\"Bob\",\"email\":\"" + newEmail
                + "\",\"password\":\"pw\"}").status()).isEqualTo(409);
        assertThat(call("GET", "/admin/users", adminToken, null).json()).isNotEmpty();

        Res updated = call("PUT", "/admin/users/" + bobId, adminToken,
                "{\"name\":\"Bobby\",\"email\":\"" + newEmail + "\",\"targetPosition\":\"QA\",\"role\":\"USER\"}");
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.header("Content-Length")).isEqualTo("0");
        assertThat(call("POST", "/admin/users/" + bobId + "/promote", adminToken, null).status()).isEqualTo(200);
        assertThat(users.findById(bobId).orElseThrow().role()).isEqualTo(Role.ADMIN);
        assertThat(call("POST", "/admin/users/" + bobId + "/demote", adminToken, null).status()).isEqualTo(200);
        assertThat(call("POST", "/admin/users/" + admin[0] + "/demote", adminToken, null).json()
                .get("error").asString()).isEqualTo("Cannot demote yourself");
        assertThat(call("DELETE", "/admin/users/" + admin[0], adminToken, null).status()).isEqualTo(400);
        assertThat(call("DELETE", "/admin/users/" + bobId, adminToken, null).status()).isEqualTo(204);
        assertThat(call("PUT", "/admin/users/" + bobId, adminToken, "{\"name\":\"x\"}").status()).isEqualTo(500);

        Res started = call("POST", "/sessions/start", adminToken,
                "{\"type\":\"HR\",\"position\":\"Ops\",\"questionCount\":3}");
        String sessionId = started.json().get("sessionId").asString();
        assertThat(call("DELETE", "/admin/sessions/" + sessionId, adminToken, null).status()).isEqualTo(204);
        assertThat(call("GET", "/sessions/" + sessionId, adminToken, null).status()).isEqualTo(404);

        Res metrics = call("GET", "/metrics", METRICS_TOKEN, null);
        assertThat(metrics.status()).isEqualTo(200);
        // Tomcat normalise l'en-tête (sans espaces) : équivalent pour Prometheus.
        assertThat(metrics.header("Content-Type").replace(" ", "")).startsWith("text/plain;version=0.0.4");
        assertThat(metrics.raw().body())
                .contains("ai_requests_total{operation=\"adaptive_question\",provider=\"ollama\",status=\"success\"}")
                .contains("ai_request_duration_seconds_bucket{")
                .contains("ai_prompt_length_chars_bucket{");
        assertThat(call("GET", "/metrics", adminToken, null).status()).isEqualTo(200);
        assertThat(call("GET", "/metrics", null, null).status()).isEqualTo(401);
    }

    // Fichiers de test ---------------------------------------------------------------------------

    private static byte[] pdf(String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                content.newLineAtOffset(40, 700);
                content.showText(text);
                content.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] multipart(String boundary, String filename, byte[] content) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                + filename + "\"\r\nContent-Type: application/pdf\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.UTF_8));
        out.write(content);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }
}
