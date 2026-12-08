package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.model.answer.Answer;
import com.pfa.interviewai.domain.model.feedback.Feedback;
import com.pfa.interviewai.domain.model.question.Question;
import com.pfa.interviewai.domain.model.session.InterviewSession;

import java.util.List;

/** Session et tout son contenu : sert à l'état d'une session (8) et au détail d'historique (12). */
public record SessionDetailsView(
        InterviewSession session,
        List<Question> questions,
        List<Answer> answers,
        List<Feedback> feedbacks) {
}
