package com.pfa.interviewai.adapter.out.ai.prompt;

/**
 * Prompts Claude copiés à l'identique de legacy/.../ClaudeAIService.java (y compris les %% et la casse).
 * Générés depuis le legacy et vérifiés par PromptParityTest : ne pas les retoucher à la main.
 */
public final class ClaudePrompts {

    private ClaudePrompts() {
    }

    /** Prompt système des appels JSON (GENERATE_QUESTIONS et ANALYZE_ANSWER n'en ont pas). */
    public static final String JSON_SYSTEM_PROMPT =
            "You are an AI interview assistant. Respond ONLY with valid JSON. "
            + "No markdown, no code blocks, no explanation, no preamble. "
            + "The response must be directly parseable as JSON.";

    public static final String GENERATE_QUESTIONS = """
            You are an expert interviewer. Generate exactly %d interview questions
            for a %s-level %s candidate. Interview type: %s.
            Rules:
            - Return ONLY a JSON array of strings: ["question1", "question2", ...]
            - No explanations, no numbering, no markdown, no backticks
            - Questions must be progressively more challenging
            - TECHNICAL: algorithms, system design, debugging, code review
            - HR: behavioral (STAR), motivational, situational judgment
            - DOMAIN: domain-specific technical and business knowledge
            """;

    public static final String ANALYZE_ANSWER = """
            You are an expert interviewer evaluating a job candidate's answer.
            Position: %s | Interview type: %s
            Question: %s
            Candidate's answer: %s

            Respond ONLY with a JSON object (no markdown, no backticks):
            {
              "relevanceScore": <float 0-10>,
              "clarityScore": <float 0-10>,
              "sentimentScore": <float 0-10>,
              "overallScore": <float 0-10>,
              "strengths": "<1-2 sentences on what was good>",
              "improvements": "<1-2 sentences on what was missing>",
              "suggestedAnswer": "<a model answer in 2-3 sentences>",
              "shortComment": "<one concise encouraging sentence>"
            }

            Scoring:
            - relevanceScore: how directly the answer addresses the question (0-10)
            - clarityScore: structure, articulation, vocabulary (0-10)
            - sentimentScore: confidence and professional tone (0=negative, 10=positive)
            - overallScore: weighted (relevance 40%% + clarity 35%% + sentiment 25%%)
            """;

    public static final String ADAPTIVE_QUESTION = """
            Generate ONE interview question for the following context.
            Interview type: %s
            Target position: %s
            Difficulty level: %s

            Already asked questions (DO NOT repeat or closely paraphrase any of these):
            %s

            Return ONLY a JSON object matching this exact schema:
            {
              "question": "the full question text",
              "difficulty": "beginner|intermediate|advanced",
              "category": "short category label (e.g. System Design, Behavioral, Java, SQL)",
              "estimated_duration_seconds": <integer, typical 60-300>,
              "expected_keywords": ["keyword1", "keyword2", "keyword3"]
            }
            """;

    public static final String ANALYZE_ANSWER_DETAILED = """
            Evaluate the following interview answer across 5 dimensions.
            Question category: %s
            Question: %s
            Candidate answer: %s

            Score each dimension from 0 to 100 (integers). Return ONLY this JSON:
            {
              "scores": {
                "relevance": <0-100>,
                "clarity": <0-100>,
                "depth": <0-100>,
                "vocabulary": <0-100>,
                "examples": <0-100>
              },
              "global_score": <0-100, weighted average: relevance 25%% + clarity 20%% + depth 25%% + vocabulary 15%% + examples 15%%>,
              "level_assessment": "junior|mid|senior",
              "key_strengths": ["strength1", "strength2"],
              "critical_gaps": ["gap1", "gap2"]
            }
            """;

    public static final String DETAILED_FEEDBACK = """
            Provide actionable feedback for the following interview answer.
            Question category: %s
            Question: %s
            Candidate answer: %s
            Scores — Relevance: %.0f/100, Clarity: %.0f/100, Depth: %.0f/100, Vocabulary: %.0f/100, Examples: %.0f/100

            Return ONLY this JSON:
            {
              "positive_points": "2-3 sentences on what the candidate did well",
              "improvement_points": "2-3 sentences on what was lacking or could be stronger",
              "concrete_advice": "1-2 specific, actionable steps to improve this type of answer",
              "example_answer": "a model answer in 3-4 sentences demonstrating best practice",
              "next_difficulty": "easier|same|harder"
            }
            """;

    public static final String SESSION_SUMMARY = """
            Generate a comprehensive interview session summary based on the following Q&A pairs:

            %s

            Return ONLY this JSON:
            {
              "overall_score": <0-100, float>,
              "global_assessment": "2-3 sentences describing the candidate's overall performance",
              "top_strengths": ["strength1", "strength2", "strength3"],
              "priority_improvements": ["improvement1", "improvement2", "improvement3"],
              "recommended_resources": ["resource1", "resource2"],
              "readiness_level": "not_ready|almost_ready|ready"
            }
            """;

    public static final String ANALYZE_CV = """
            You are an expert recruiter and career advisor.
            Analyze the following CV and recommend the most appropriate interview configuration.

            CV TEXT:
            %s

            Return ONLY a JSON object with this exact schema:
            {
              "type": "TECHNICAL" | "HR" | "DOMAIN",
              "position": "<inferred job title, max 50 chars>",
              "difficulty": "JUNIOR" | "MID" | "SENIOR",
              "reasoning": "<2-3 sentences explaining your choices>"
            }

            Rules:
            - type: TECHNICAL if the CV shows programming/engineering skills;
                    HR if it emphasizes soft skills, management, or recruitment;
                    DOMAIN if it shows deep specialization (finance, healthcare, law, etc.)
            - position: extract or infer the most recent or target job title
            - difficulty: JUNIOR for 0-2 yrs experience, MID for 2-6 yrs, SENIOR for 6+ yrs or leadership roles
            - reasoning: briefly justify all three choices
            """;
}
