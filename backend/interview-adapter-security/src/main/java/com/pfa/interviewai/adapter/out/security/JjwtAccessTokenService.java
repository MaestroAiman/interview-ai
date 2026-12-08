package com.pfa.interviewai.adapter.out.security;

import com.pfa.interviewai.application.port.out.AccessTokenIssuer;
import com.pfa.interviewai.application.port.out.AccessTokenVerifier;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.util.Date;
import java.util.Optional;

/**
 * Jetons identiques à ceux du legacy : sujet = email, claims « userId » et « role »,
 * signature HMAC dont l'algorithme dépend de la longueur de la clé (HS256 pour 256 bits).
 * Un jeton émis par l'un des deux backends est donc accepté par l'autre.
 */
public class JjwtAccessTokenService implements AccessTokenIssuer, AccessTokenVerifier {

    static final String USER_ID = "userId";
    static final String ROLE = "role";

    private final SecretKey key;
    private final Duration lifetime;
    private final Clock clock;

    public JjwtAccessTokenService(String base64Secret, Duration lifetime, Clock clock) {
        this.key = decodeKey(base64Secret);
        this.lifetime = lifetime;
        this.clock = clock;
    }

    private static SecretKey decodeKey(String base64Secret) {
        if (base64Secret == null || base64Secret.isBlank()) {
            throw new IllegalStateException(
                    "JWT_SECRET n'est pas défini : ajoutez-le dans backend/.env (voir .env.example)");
        }
        try {
            return Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret.trim()));
        } catch (DecodingException | WeakKeyException e) {
            throw new IllegalStateException(
                    "JWT_SECRET doit être une clé encodée en Base64 d'au moins 256 bits (32 octets)", e);
        }
    }

    @Override
    public String issue(String email, String userId, String role) {
        long now = clock.millis();
        return Jwts.builder()
                .subject(email)
                .claim(USER_ID, userId)
                .claim(ROLE, role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + lifetime.toMillis()))
                .signWith(key)
                .compact();
    }

    @Override
    public Optional<AuthenticatedUser> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .clock(() -> new Date(clock.millis()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(new AuthenticatedUser(claims.get(USER_ID, String.class), claims.getSubject(),
                    claims.get(ROLE, String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
