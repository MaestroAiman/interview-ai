package com.pfa.interviewai.adapter.in.rest.error;

import org.springframework.http.HttpStatus;

/**
 * Erreur produite par l'adaptateur lui-même (validation d'entrée, fichier illisible) : le statut et le
 * message sont renvoyés tels quels, quel que soit le profil d'erreur de l'endpoint.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    public HttpStatus status() {
        return status;
    }
}
