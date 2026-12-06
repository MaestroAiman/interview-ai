package com.pfa.interviewai.adapter.in.rest.dto;

public record AdminUserCreateRequest(String name, String email, String password, String role,
                                     String targetPosition) {
}
