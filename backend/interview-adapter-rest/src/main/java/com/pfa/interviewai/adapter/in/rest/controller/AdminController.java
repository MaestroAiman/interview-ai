package com.pfa.interviewai.adapter.in.rest.controller;

import com.pfa.interviewai.adapter.in.rest.dto.AdminDashboardResponse;
import com.pfa.interviewai.adapter.in.rest.dto.AdminUserCreateRequest;
import com.pfa.interviewai.adapter.in.rest.dto.AdminUserUpdateRequest;
import com.pfa.interviewai.adapter.in.rest.dto.UserAdminResponse;
import com.pfa.interviewai.adapter.in.rest.error.ErrorProfile;
import com.pfa.interviewai.adapter.in.rest.error.LegacyErrors;
import com.pfa.interviewai.adapter.in.rest.mapper.JsonMapper;
import com.pfa.interviewai.application.port.in.DeleteSessionUseCase;
import com.pfa.interviewai.application.port.in.GetAdminDashboardUseCase;
import com.pfa.interviewai.application.port.in.ManageUsersUseCase;
import com.pfa.interviewai.application.port.in.ManageUsersUseCase.CreateUserCommand;
import com.pfa.interviewai.application.port.in.ManageUsersUseCase.UpdateUserCommand;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administration (endpoints 15 à 22), réservée au rôle ADMIN par SecurityConfig : sans ce rôle,
 * 403 sans corps, même sans jeton (A12). Les réponses « 200 sans corps » gardent Content-Length: 0.
 */
@RestController
@RequestMapping("/api/admin")
@LegacyErrors(ErrorProfile.ADMIN)
class AdminController {

    private final GetAdminDashboardUseCase dashboard;
    private final ManageUsersUseCase users;
    private final DeleteSessionUseCase sessions;

    AdminController(GetAdminDashboardUseCase dashboard, ManageUsersUseCase users, DeleteSessionUseCase sessions) {
        this.dashboard = dashboard;
        this.users = users;
        this.sessions = sessions;
    }

    @GetMapping("/dashboard")
    AdminDashboardResponse dashboard() {
        return JsonMapper.adminDashboard(dashboard.getDashboard());
    }

    @GetMapping("/users")
    List<UserAdminResponse> listUsers() {
        return users.listUsers().stream().map(JsonMapper::user).toList();
    }

    @PostMapping("/users")
    @LegacyErrors(ErrorProfile.ADMIN_CREATE)
    ResponseEntity<UserAdminResponse> createUser(@RequestBody(required = false) AdminUserCreateRequest request) {
        Requests.require(request);
        var created = users.createUser(new CreateUserCommand(request.name(), request.email(), request.password(),
                request.role(), request.targetPosition()));
        return ResponseEntity.status(HttpStatus.CREATED).body(JsonMapper.user(created));
    }

    /** Id inconnu : 500, comme le legacy (A10, 404 en backlog). */
    @PutMapping("/users/{userId}")
    ResponseEntity<Void> updateUser(@PathVariable("userId") String userId,
                                    @RequestBody(required = false) AdminUserUpdateRequest request) {
        Requests.require(request);
        users.updateUser(new UpdateUserCommand(userId, request.name(), request.email(), request.targetPosition(),
                request.role()));
        return emptyOk();
    }

    @DeleteMapping("/users/{userId}")
    ResponseEntity<Void> deleteUser(@AuthenticationPrincipal AuthenticatedUser admin,
                                    @PathVariable("userId") String userId) {
        users.deleteUser(admin.userId(), userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{userId}/promote")
    ResponseEntity<Void> promote(@PathVariable("userId") String userId) {
        users.promote(userId);
        return emptyOk();
    }

    @PostMapping("/users/{userId}/demote")
    ResponseEntity<Void> demote(@AuthenticationPrincipal AuthenticatedUser admin,
                                @PathVariable("userId") String userId) {
        users.demote(admin.userId(), userId);
        return emptyOk();
    }

    @DeleteMapping("/sessions/{sessionId}")
    ResponseEntity<Void> deleteSession(@PathVariable("sessionId") String sessionId) {
        sessions.deleteSession(sessionId);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<Void> emptyOk() {
        return ResponseEntity.ok().contentLength(0).build();
    }
}
