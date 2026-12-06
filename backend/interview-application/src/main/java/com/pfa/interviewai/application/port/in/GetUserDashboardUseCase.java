package com.pfa.interviewai.application.port.in;

import com.pfa.interviewai.domain.policy.UserDashboard;

import java.time.ZoneId;

public interface GetUserDashboardUseCase {

    UserDashboard getDashboard(String userId, ZoneId zone);
}
