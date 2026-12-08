package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.out.AiProvider;
import com.pfa.interviewai.application.port.out.AiProviderRegistry;
import com.pfa.interviewai.domain.model.ai.AdaptiveLevel;
import com.pfa.interviewai.domain.model.ai.AiProviderName;
import com.pfa.interviewai.domain.model.ai.AnswerAnalysis;
import com.pfa.interviewai.domain.model.ai.ClassicEvaluation;
import com.pfa.interviewai.domain.model.ai.FeedbackNarrative;
import com.pfa.interviewai.domain.model.ai.QaPair;
import com.pfa.interviewai.domain.model.cv.CvRecommendation;
import com.pfa.interviewai.domain.model.question.GeneratedQuestion;
import com.pfa.interviewai.domain.model.session.SessionSummary;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Fournisseur d'IA scriptable : enregistre les appels et renvoie des valeurs prévisibles. */
final class FakeAi implements AiProvider {

    final AiProviderName name;
    final List<String> calls = new ArrayList<>();
    final List<AdaptiveLevel> requestedLevels = new ArrayList<>();
    List<QaPair> lastPairs;
    float nextGlobalScore = 80;
    RuntimeException failure;
    Supplier<Boolean> ping = () -> true;
    Supplier<CvRecommendation> cv = () -> new CvRecommendation("TECHNICAL", "Backend Dev", "MID", "Java");
    int questionCounter;

    FakeAi(AiProviderName name) {
        this.name = name;
    }

    private void record(String call) {
        calls.add(call);
        if (failure != null) {
            throw failure;
        }
    }

    @Override
    public AiProviderName name() {
        return name;
    }

    @Override
    public String model() {
        return name.id() + "-model";
    }

    @Override
    public String endpointUrl() {
        return name == AiProviderName.OLLAMA ? "http://ollama:11434" : null;
    }

    @Override
    public List<String> generateQuestions(String type, String position, String difficulty, int count) {
        record("generateQuestions");
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            out.add(name.id() + " q" + i);
        }
        return out;
    }

    @Override
    public ClassicEvaluation evaluateAnswer(String question, String answerText, String position, String type) {
        record("evaluateAnswer");
        return new ClassicEvaluation(8, 6, 4, 7, "s", "i", "sa", "sc");
    }

    @Override
    public GeneratedQuestion generateAdaptiveQuestion(String type, String position, AdaptiveLevel level,
                                                      List<String> askedQuestions) {
        record("generateAdaptiveQuestion");
        requestedLevels.add(level);
        return new GeneratedQuestion("Q" + (++questionCounter), "Java", level.promptValue(), 60, List.of("jvm"));
    }

    @Override
    public AnswerAnalysis analyzeAnswer(String question, String category, String answerText) {
        record("analyzeAnswer");
        float g = nextGlobalScore;
        return new AnswerAnalysis(g / 10, g / 10, g / 10, g, g, g, g, "mid", List.of("k"), List.of("c"));
    }

    @Override
    public FeedbackNarrative writeFeedback(String question, String answerText, String category,
                                           AnswerAnalysis analysis) {
        record("writeFeedback");
        return FeedbackNarrative.of("pos", "imp", "advice", "example", "same");
    }

    @Override
    public SessionSummary summarizeSession(List<QaPair> qaPairs) {
        record("summarizeSession");
        lastPairs = qaPairs;
        return new SessionSummary(55, "Good", List.of("a"), List.of("b"), List.of("c"), "ready");
    }

    @Override
    public boolean ping() {
        record("ping");
        return ping.get();
    }

    @Override
    public CvRecommendation analyzeCv(String cvText) {
        record("analyzeCv");
        return cv.get();
    }

    /** Registre à deux fournisseurs ; le défaut de configuration est OLLAMA. */
    static final class Registry implements AiProviderRegistry {
        final Map<AiProviderName, FakeAi> providers = new EnumMap<>(AiProviderName.class);
        AiProviderName defaultName = AiProviderName.OLLAMA;

        Registry() {
            providers.put(AiProviderName.CLAUDE, new FakeAi(AiProviderName.CLAUDE));
            providers.put(AiProviderName.OLLAMA, new FakeAi(AiProviderName.OLLAMA));
        }

        FakeAi claude() {
            return providers.get(AiProviderName.CLAUDE);
        }

        FakeAi ollama() {
            return providers.get(AiProviderName.OLLAMA);
        }

        @Override
        public AiProvider resolve(AiProviderName requested) {
            return get(requested != null ? requested : defaultName);
        }

        @Override
        public AiProvider get(AiProviderName name) {
            return providers.get(name);
        }
    }
}
