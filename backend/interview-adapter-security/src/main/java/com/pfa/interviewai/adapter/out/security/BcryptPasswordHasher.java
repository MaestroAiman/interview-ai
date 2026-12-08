package com.pfa.interviewai.adapter.out.security;

import com.pfa.interviewai.application.port.out.PasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * BCrypt (12 tours, comme le legacy) ; reconnaît aussi les anciens hash SHA-256 hexadécimaux,
 * qui sont remplacés par du BCrypt à la connexion suivante.
 */
public class BcryptPasswordHasher implements PasswordHasher {

    static final int ROUNDS = 12;
    private static final Pattern LEGACY_SHA256_HEX = Pattern.compile("^[0-9a-f]{64}$");

    private final BCryptPasswordEncoder encoder;

    public BcryptPasswordHasher() {
        this(ROUNDS);
    }

    /** Nombre de tours configurable pour accélérer les tests. */
    public BcryptPasswordHasher(int rounds) {
        this.encoder = new BCryptPasswordEncoder(rounds);
    }

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null) {
            return false;
        }
        if (isLegacy(storedHash)) {
            return MessageDigest.isEqual(sha256Hex(rawPassword).getBytes(StandardCharsets.US_ASCII),
                    storedHash.getBytes(StandardCharsets.US_ASCII));
        }
        return encoder.matches(rawPassword, storedHash);
    }

    @Override
    public boolean isLegacy(String storedHash) {
        return storedHash != null && LEGACY_SHA256_HEX.matcher(storedHash).matches();
    }

    static String sha256Hex(String raw) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
