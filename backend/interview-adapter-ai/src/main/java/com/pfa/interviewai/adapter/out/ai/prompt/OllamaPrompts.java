package com.pfa.interviewai.adapter.out.ai.prompt;

/**
 * Prompts Ollama copiés à l'identique de legacy/.../OllamaAIService.java (y compris les %% et la casse).
 * Générés depuis le legacy et vérifiés par PromptParityTest : ne pas les retoucher à la main.
 */
public final class OllamaPrompts {

    private OllamaPrompts() {
    }

    public static final String SYSTEM_PROMPT =
            "You are InterviewAI, a professional interview simulator. "
            + "CRITICAL RULE: You ALWAYS respond with valid JSON only. "
            + "Never add markdown formatting, code blocks, explanations, or any text outside the JSON object. "
            + "Your entire response must be directly parseable by JSON.parse() with no preprocessing.";

    public static final String GENERATE_QUESTIONS = """
            Generate exactly %d interview questions for a %s-level %s candidate. Interview type: %s.
            Respond ONLY with a JSON object in exactly this format (replace the example questions with real new ones tailored to the position):
            {
              "questions": [
                "Walk me through your design process when starting a new project from scratch.",
                "Describe a time you had to defend a design decision to a skeptical stakeholder.",
                "How do you measure the success of a user experience you have shipped?"
              ]
            }
            Each item must be a complete, non-empty interview question specific to the candidate's position.
            Questions must progress from easier to harder.
            """;

    public static final String ANALYZE_ANSWER = """
            Evaluate this interview answer and return an accurate JSON assessment.
            Position: %s | Interview type: %s
            Question: %s
            Candidate answer: %s

            Scoring rubric for floats 0.0-10.0 (apply strictly):
            - 0.0-1.5: No answer, "I don't know", completely off-topic, or blank
            - 1.6-3.5: Only keywords repeated, no real understanding demonstrated
            - 3.6-5.5: Partial answer with basic understanding, lacks depth or examples
            - 5.6-7.5: Solid answer with relevant content and some structure
            - 7.6-9.0: Strong answer with concrete examples and clear structure
            - 9.1-10.0: Exceptional answer with metrics, nuanced insight, and originality

            CRITICAL: If the candidate says "I don't know" or gives an empty/irrelevant answer, relevanceScore MUST be below 2.0 and overallScore MUST be below 2.5.
            Do NOT use the placeholder values in the format below as your scores — assign based solely on actual answer quality.

            Respond ONLY with a JSON object in exactly this format (replace ALL placeholder values with your real assessment):
            {
              "relevanceScore": <float 0.0-10.0>,
              "clarityScore": <float 0.0-10.0>,
              "sentimentScore": <float 0.0-10.0>,
              "overallScore": <float 0.0-10.0>,
              "strengths": "<specific strength observed in this answer>",
              "improvements": "<specific improvement needed for this answer>",
              "suggestedAnswer": "<a model answer for this specific question>",
              "shortComment": "<one sentence of direct, honest feedback>"
            }
            All score fields must be floats between 0.0 and 10.0. All text fields must be non-empty strings.
            """;

    public static final String ADAPTIVE_QUESTION = """
            Generate ONE interview question for this context:
            - Interview type: %s
            - Target position: %s
            - Difficulty level: %s
            - Already asked (DO NOT repeat or paraphrase any of these, and avoid their categories): %s

            IMPORTANT: Generate a question on a COMPLETELY DIFFERENT topic from those already asked.
            The question must be specifically relevant to the position and interview type provided.
            Do NOT use generic filler questions.

            Respond ONLY with a JSON object in exactly this format (the values below are placeholders — replace ALL of them with your actual output):
            {
              "question": "<Your generated question text goes here>",
              "difficulty": "<beginner|intermediate|advanced>",
              "category": "<topic category>",
              "estimated_duration_seconds": <90|120|180|240>,
              "expected_keywords": ["<keyword1>", "<keyword2>", "<keyword3>"]
            }
            The "difficulty" field must be exactly one of: beginner, intermediate, advanced.
            """;

    public static final String ANALYZE_ANSWER_DETAILED = """
            Analyze this interview answer objectively and assign accurate scores.
            Question: %s
            Category: %s
            Candidate's answer: %s

            Scoring rubric (apply strictly based on the actual answer above):
            - 0-15: No answer, "I don't know", completely off-topic, or blank
            - 16-35: Only keywords repeated from the question, no real understanding demonstrated
            - 36-55: Partial answer with basic understanding, lacks depth or concrete examples
            - 56-75: Solid answer with relevant content and some structure
            - 76-90: Strong answer with concrete examples, clear structure, and domain insight
            - 91-100: Exceptional answer with metrics, nuanced understanding, and originality

            CRITICAL RULES:
            - If the candidate's answer is empty, says "I don't know", or simply repeats words from the question without adding substance, relevance MUST be below 20 and global_score MUST be below 25.
            - Do NOT assign scores based on the placeholder values shown in the format below — assign scores based solely on the actual answer quality.
            - key_strengths and critical_gaps must reference specific content from the candidate's answer, not generic observations.

            Respond ONLY with a JSON object in exactly this format (the numeric values below are placeholders — replace ALL of them with your real assessment):
            {
              "scores": {
                "relevance": <integer 0-100>,
                "clarity": <integer 0-100>,
                "depth": <integer 0-100>,
                "vocabulary": <integer 0-100>,
                "examples": <integer 0-100>
              },
              "global_score": <integer 0-100, weighted average: relevance 30%% + clarity 20%% + depth 25%% + vocabulary 10%% + examples 15%%>,
              "level_assessment": "<junior|mid|senior>",
              "key_strengths": ["<specific strength observed in this answer>"],
              "critical_gaps": ["<specific gap observed in this answer>"]
            }
            All score fields must be integers 0-100. The "level_assessment" must be exactly one of: junior, mid, senior.
            """;

    public static final String DETAILED_FEEDBACK = """
            Generate specific, constructive interview feedback based strictly on the actual answer provided.
            Question: %s
            Candidate's answer: %s
            Scores: Relevance %.0f/100, Clarity %.0f/100, Depth %.0f/100, Vocabulary %.0f/100, Examples %.0f/100

            Base your feedback ONLY on the candidate's actual answer above — not on generic interview advice.
            If the answer was weak or empty, be honest about it. If it was strong, acknowledge specifically what made it strong.

            Respond ONLY with a JSON object in exactly this format (replace ALL placeholder values with your real feedback):
            {
              "positive_points": "<2-3 sentences specifically about what this candidate did well in their actual answer, or 'No significant strengths were demonstrated in this answer' if the answer was poor>",
              "improvement_points": "<2-3 sentences on what was specifically lacking or unclear in this answer>",
              "concrete_advice": "<1-2 actionable steps this specific candidate should practice based on their weaknesses>",
              "example_answer": "<a model answer in 3-4 sentences for this specific question>",
              "next_difficulty": "<easier if Depth or Relevance score below 40, harder if both above 75, same otherwise>"
            }
            The "next_difficulty" field must be exactly one of: easier, same, harder.
            """;

    public static final String SESSION_SUMMARY = """
            Generate an honest and accurate interview session summary based on the actual Q&A and scores below.
            Questions, answers, and scores:
            %s

            IMPORTANT scoring rules:
            - The overall_score must reflect the actual average of the scores shown above. Do NOT invent a score.
            - If most scores are below 40, readiness_level must be "not_ready".
            - If most scores are above 75, readiness_level must be "ready".
            - Otherwise, readiness_level must be "almost_ready".
            - top_strengths and priority_improvements must reference specific patterns observed across the actual answers above.
            - recommended_resources must be real, specific books, websites, or courses relevant to the weaknesses identified.

            Respond ONLY with a JSON object in exactly this format (replace ALL placeholder values with your real assessment):
            {
              "overall_score": <float 0.0-100.0, weighted average of the scores shown above>,
              "global_assessment": "<honest 2-3 sentence assessment summarizing the candidate's actual performance across all answers>",
              "top_strengths": ["<specific strength observed across answers>", "<another strength>"],
              "priority_improvements": ["<specific area needing improvement based on answers>", "<another area>"],
              "recommended_resources": ["<specific book, course, or website relevant to the gaps>", "<another resource>"],
              "readiness_level": "<not_ready|almost_ready|ready based on the rules above>"
            }
            The "overall_score" must be a float 0.0-100.0. The "readiness_level" must be exactly one of: not_ready, almost_ready, ready.
            """;

    public static final String ANALYZE_CV = """
            You are an expert recruiter. Analyze the following CV and recommend the most appropriate interview configuration.

            CV TEXT:
            %s

            Respond ONLY with a JSON object in exactly this format (replace example values with your real analysis of the CV above):
            {
              "type": "TECHNICAL",
              "position": "Senior Software Engineer",
              "difficulty": "SENIOR",
              "reasoning": "The CV shows 8+ years of backend engineering with leadership of distributed systems projects, indicating a senior technical role."
            }
            The "type" field must be exactly one of: TECHNICAL, HR, DOMAIN.
            The "difficulty" field must be exactly one of: JUNIOR, MID, SENIOR.
            """;
}
