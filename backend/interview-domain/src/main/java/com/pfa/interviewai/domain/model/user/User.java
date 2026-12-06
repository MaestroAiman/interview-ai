package com.pfa.interviewai.domain.model.user;

public record User(
        String id,
        String name,
        String email,
        String passwordHash,
        Role role,
        String targetPosition,
        String createdAt) {

    public User {
        role = role == null ? Role.USER : role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public User withPasswordHash(String newHash) {
        return new User(id, name, email, newHash, role, targetPosition, createdAt);
    }

    public User withRole(Role newRole) {
        return new User(id, name, email, passwordHash, newRole, targetPosition, createdAt);
    }

    public User withProfile(String newName, String newTargetPosition) {
        return new User(id, newName, email, passwordHash, role, newTargetPosition, createdAt);
    }

    public User withDetails(String newName, String newEmail, String newTargetPosition, Role newRole) {
        return new User(id, newName, newEmail, passwordHash, newRole == null ? role : newRole, newTargetPosition, createdAt);
    }
}
