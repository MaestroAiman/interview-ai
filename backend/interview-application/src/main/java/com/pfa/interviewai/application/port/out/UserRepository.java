package com.pfa.interviewai.application.port.out;

import com.pfa.interviewai.domain.model.user.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository {

    User save(User user);

    void update(User user);

    Optional<User> findById(String id);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findAll();

    void delete(String id);
}
