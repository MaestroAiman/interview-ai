package com.pfa.interviewai.adapter.in.rest.dto;

/** role null : rôle inchangé. */
public record AdminUserUpdateRequest(String name, String email, String targetPosition, String role) {
}
