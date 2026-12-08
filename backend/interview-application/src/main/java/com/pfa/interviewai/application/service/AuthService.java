package com.pfa.interviewai.application.service;

import com.pfa.interviewai.application.port.in.AuthResult;
import com.pfa.interviewai.application.port.in.LoginUseCase;
import com.pfa.interviewai.application.port.in.RegisterUserUseCase;
import com.pfa.interviewai.application.port.out.AccessTokenIssuer;
import com.pfa.interviewai.application.port.out.IdGenerator;
import com.pfa.interviewai.application.port.out.PasswordHasher;
import com.pfa.interviewai.application.port.out.UserRepository;
import com.pfa.interviewai.domain.exception.EmailAlreadyRegisteredException;
import com.pfa.interviewai.domain.exception.InvalidCredentialsException;
import com.pfa.interviewai.domain.model.user.Role;
import com.pfa.interviewai.domain.model.user.User;

import java.time.Clock;
import java.time.Instant;

public class AuthService implements RegisterUserUseCase, LoginUseCase {

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final AccessTokenIssuer tokens;
    private final IdGenerator ids;
    private final Clock clock;

    public AuthService(UserRepository users, PasswordHasher hasher, AccessTokenIssuer tokens,
                       IdGenerator ids, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.tokens = tokens;
        this.ids = ids;
        this.clock = clock;
    }

    @Override
    public AuthResult register(RegisterCommand command) {
        if (users.existsByEmail(command.email())) {
            throw new EmailAlreadyRegisteredException();
        }
        User user = users.save(new User(ids.newId(), command.name(), command.email(),
                hasher.hash(command.password()), Role.USER, null, Instant.now(clock).toString()));
        String token = tokens.issue(user.email(), user.id(), user.role().name());
        // Le legacy renvoie le nom de la requête et non celui enregistré : identique ici.
        return new AuthResult(token, user.id(), command.name(), user.role().name());
    }

    @Override
    public AuthResult login(LoginCommand command) {
        User user = users.findByEmail(command.email()).orElseThrow(InvalidCredentialsException::new);
        if (!hasher.matches(command.password(), user.passwordHash())) {
            throw new InvalidCredentialsException();
        }
        if (hasher.isLegacy(user.passwordHash())) {
            user = user.withPasswordHash(hasher.hash(command.password()));
            users.update(user);
        }
        String token = tokens.issue(user.email(), user.id(), user.role().name());
        return new AuthResult(token, user.id(), user.name(), user.role().name());
    }
}
