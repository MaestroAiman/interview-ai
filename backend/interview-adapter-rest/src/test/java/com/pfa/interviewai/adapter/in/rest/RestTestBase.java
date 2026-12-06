package com.pfa.interviewai.adapter.in.rest;

import com.pfa.interviewai.application.port.in.AnalyzeCvUseCase;
import com.pfa.interviewai.application.port.in.BenchmarkAiProvidersUseCase;
import com.pfa.interviewai.application.port.in.CheckAiHealthUseCase;
import com.pfa.interviewai.application.port.in.DeleteSessionUseCase;
import com.pfa.interviewai.application.port.in.EndSessionUseCase;
import com.pfa.interviewai.application.port.in.GetAdminDashboardUseCase;
import com.pfa.interviewai.application.port.in.GetHistoryPageUseCase;
import com.pfa.interviewai.application.port.in.GetProfileUseCase;
import com.pfa.interviewai.application.port.in.GetProgressUseCase;
import com.pfa.interviewai.application.port.in.GetSessionDetailsUseCase;
import com.pfa.interviewai.application.port.in.GetSessionStateUseCase;
import com.pfa.interviewai.application.port.in.GetUserDashboardUseCase;
import com.pfa.interviewai.application.port.in.LoginUseCase;
import com.pfa.interviewai.application.port.in.ManageUsersUseCase;
import com.pfa.interviewai.application.port.in.RegisterUserUseCase;
import com.pfa.interviewai.application.port.in.StartAdaptiveSessionUseCase;
import com.pfa.interviewai.application.port.in.SubmitAdaptiveAnswerUseCase;
import com.pfa.interviewai.application.port.in.SubmitClassicAnswerUseCase;
import com.pfa.interviewai.application.port.in.UpdateProfileUseCase;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/**
 * Contexte partagé par les tests de l'adaptateur REST : vrais contrôleurs, sécurité et gestion d'erreurs,
 * cas d'usage simulés. Les requêtes passent par le contexte /interview-ai, comme en production.
 */
@SpringBootTest(classes = RestTestApplication.class)
@AutoConfigureMockMvc
public abstract class RestTestBase {

    protected static final String CONTEXT = "/interview-ai";

    @Autowired protected MockMvc mvc;

    @MockitoBean protected RegisterUserUseCase register;
    @MockitoBean protected LoginUseCase login;
    @MockitoBean protected GetProfileUseCase getProfile;
    @MockitoBean protected UpdateProfileUseCase updateProfile;
    @MockitoBean protected StartAdaptiveSessionUseCase startSession;
    @MockitoBean protected SubmitAdaptiveAnswerUseCase submitAnswer;
    @MockitoBean protected GetSessionStateUseCase sessionState;
    @MockitoBean protected EndSessionUseCase endSession;
    @MockitoBean protected SubmitClassicAnswerUseCase classicAnswer;
    @MockitoBean protected GetHistoryPageUseCase historyPage;
    @MockitoBean protected GetSessionDetailsUseCase sessionDetails;
    @MockitoBean protected AnalyzeCvUseCase analyzeCv;
    @MockitoBean protected CheckAiHealthUseCase aiHealth;
    @MockitoBean protected GetAdminDashboardUseCase adminDashboard;
    @MockitoBean protected ManageUsersUseCase manageUsers;
    @MockitoBean protected DeleteSessionUseCase deleteSession;
    @MockitoBean protected BenchmarkAiProvidersUseCase benchmark;
    @MockitoBean protected GetUserDashboardUseCase userDashboard;
    @MockitoBean protected GetProgressUseCase progress;

    /** Requête sous le contexte de l'application (/interview-ai). */
    protected static <B extends AbstractMockHttpServletRequestBuilder<B>> B at(B builder) {
        return builder.contextPath(CONTEXT);
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }
}
