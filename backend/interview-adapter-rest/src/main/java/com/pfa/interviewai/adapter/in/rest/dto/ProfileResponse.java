package com.pfa.interviewai.adapter.in.rest.dto;

/** Profil de GET /profile ; {@code id} est un ajout pour le web (Android l'ignore). */
public record ProfileResponse(String id, String name, String email, String targetPosition, String role) {
}
