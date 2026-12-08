package com.pfa.interviewai.security;

import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/**
 * Centralized password hashing. New/updated passwords are always hashed with
 * salted BCrypt; {@link #matches} also accepts the legacy unsalted SHA-256
 * hex digests written before this change so existing accounts keep working,
 * and callers should re-hash with {@link #hash} on successful legacy login.
 */
public final class PasswordHasher {

    private static final int BCRYPT_ROUNDS = 12;
    private static final Pattern LEGACY_SHA256_HEX = Pattern.compile("^[0-9a-f]{64}$");

    private PasswordHasher() {
    }

    public static String hash(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt(BCRYPT_ROUNDS));
    }

    public static boolean matches(String password, String storedHash) {
        if (isLegacySha256(storedHash)) {
            return legacySha256(password).equals(storedHash);
        }
        return BCrypt.checkpw(password, storedHash);
    }

    public static boolean isLegacySha256(String storedHash) {
        return storedHash != null && LEGACY_SHA256_HEX.matcher(storedHash).matches();
    }

    private static String legacySha256(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Password hashing failed", e);
        }
    }
}
