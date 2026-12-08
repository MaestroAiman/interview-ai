package com.pfa.interviewai.adapter.out.firestore;

import com.google.api.core.ApiFuture;

import java.util.concurrent.ExecutionException;

/** Attente bloquante d'un appel Firestore, comme le legacy. */
final class Futures {

    private Futures() {
    }

    static <T> T await(ApiFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FirestoreAccessException("Firestore call interrupted", e);
        } catch (ExecutionException e) {
            throw new FirestoreAccessException("Firestore call failed: " + e.getCause().getMessage(), e.getCause());
        }
    }

    /** Erreur technique d'accès à la base : traduite en 500 par l'adaptateur REST. */
    public static final class FirestoreAccessException extends RuntimeException {
        FirestoreAccessException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
