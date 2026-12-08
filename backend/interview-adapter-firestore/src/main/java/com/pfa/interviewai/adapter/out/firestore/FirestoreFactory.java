package com.pfa.interviewai.adapter.out.firestore;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.function.Supplier;

/** Création du client Firestore : compte de service, ou émulateur si un hôte est fourni. */
public final class FirestoreFactory {

    private FirestoreFactory() {
    }

    /**
     * @param emulatorHost hôte:port de l'émulateur (variable FIRESTORE_EMULATOR_HOST), ou null
     * @param credentials  flux du fichier de compte de service, ignoré avec l'émulateur
     */
    public static Firestore create(String projectId, String emulatorHost, Supplier<InputStream> credentials) {
        FirestoreOptions.Builder options = FirestoreOptions.newBuilder().setProjectId(projectId);
        if (emulatorHost != null && !emulatorHost.isBlank()) {
            // Ne pas forcer NoCredentials : avec l'émulateur, ce réglage fait échouer la connexion gRPC
            // (« First received frame was not SETTINGS »). setEmulatorHost gère seul les identifiants.
            options.setEmulatorHost(emulatorHost);
        } else {
            try (InputStream in = credentials.get()) {
                if (in == null) {
                    throw new IllegalStateException("firebase-service-account.json not found");
                }
                options.setCredentials(GoogleCredentials.fromStream(in));
            } catch (IOException e) {
                throw new UncheckedIOException("Firebase initialization failed", e);
            }
        }
        return options.build().getService();
    }
}
