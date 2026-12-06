package com.pfa.interviewai.bean;

import com.pfa.interviewai.model.InterviewSession;
import com.pfa.interviewai.service.SessionService;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Named
@ViewScoped
public class HistoryBean implements Serializable {

    private static final Logger log = Logger.getLogger(HistoryBean.class.getName());

    @Inject private SessionService sessionService;
    @Inject private AuthBean authBean;

    private List<InterviewSession> sessions = Collections.emptyList();

    public void init() {
        try {
            if (authBean.getCurrentUser() != null) {
                sessions = sessionService.findByUserId(authBean.getCurrentUser().getId());
            }
        } catch (Exception e) {
            log.log(Level.WARNING, "Failed to load session history", e);
        }
    }

    public List<InterviewSession> getSessions() { return sessions; }
}
