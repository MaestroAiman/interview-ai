package com.pfa.interviewai.adapter.out.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityAdapterTest {

    private static final String SECRET = "dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQ=";
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC);
    private final JjwtAccessTokenService tokens = new JjwtAccessTokenService(SECRET, Duration.ofHours(24), clock);

    @Test
    void issuedTokenCarriesLegacyClaims() {
        String jwt = tokens.issue("ana@x.io", "u1", "ADMIN");
        var claims = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET)))
                .clock(() -> Date.from(clock.instant())).build().parseSignedClaims(jwt);
        assertThat(claims.getHeader().getAlgorithm()).isEqualTo("HS256");
        assertThat(claims.getPayload().getSubject()).isEqualTo("ana@x.io");
        assertThat(claims.getPayload().get("userId")).isEqualTo("u1");
        assertThat(claims.getPayload().get("role")).isEqualTo("ADMIN");
        assertThat(claims.getPayload().getExpiration().toInstant())
                .isEqualTo(Instant.parse("2026-03-11T12:00:00Z"));

        var user = tokens.verify(jwt).orElseThrow();
        assertThat(user.userId()).isEqualTo("u1");
        assertThat(user.email()).isEqualTo("ana@x.io");
        assertThat(user.isAdmin()).isTrue();
    }

    @Test
    void acceptsTokenSignedLikeTheLegacy() {
        // Même construction que JwtUtil du legacy.
        String legacyJwt = Jwts.builder().subject("b@x.io").claim("userId", "u2").claim("role", "USER")
                .issuedAt(Date.from(clock.instant()))
                .expiration(Date.from(clock.instant().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(SECRET))).compact();
        assertThat(tokens.verify(legacyJwt)).hasValueSatisfying(u -> assertThat(u.role()).isEqualTo("USER"));
    }

    @Test
    void rejectsExpiredTamperedAndGarbageTokens() {
        String jwt = tokens.issue("a@x.io", "u1", "USER");
        var later = new JjwtAccessTokenService(SECRET, Duration.ofHours(24),
                Clock.offset(clock, Duration.ofHours(25)));
        assertThat(later.verify(jwt)).isEmpty();

        var otherKey = new JjwtAccessTokenService("b3RoZXItc2VjcmV0LW90aGVyLXNlY3JldC1vdGhlci0xMjM=",
                Duration.ofHours(24), clock);
        assertThat(otherKey.verify(jwt)).isEmpty();
        assertThat(tokens.verify("not.a.jwt")).isEmpty();
        assertThat(tokens.verify(null)).isEmpty();
    }

    @Test
    void rejectsMissingOrWeakSecretAtStartup() {
        assertThatThrownBy(() -> new JjwtAccessTokenService(" ", Duration.ofHours(1), clock))
                .hasMessageContaining("JWT_SECRET n'est pas défini");
        assertThatThrownBy(() -> new JjwtAccessTokenService("c2hvcnQ=", Duration.ofHours(1), clock))
                .hasMessageContaining("au moins 256 bits");
        assertThatThrownBy(() -> new JjwtAccessTokenService("not base64 !!", Duration.ofHours(1), clock))
                .hasMessageContaining("Base64");
    }

    @Test
    void bcryptAndLegacySha256() {
        var hasher = new BcryptPasswordHasher(4);
        String hash = hasher.hash("secret");
        assertThat(hash).startsWith("$2a$04$");
        assertThat(hasher.matches("secret", hash)).isTrue();
        assertThat(hasher.matches("wrong", hash)).isFalse();
        assertThat(hasher.isLegacy(hash)).isFalse();

        String sha = BcryptPasswordHasher.sha256Hex("secret");
        assertThat(sha).isEqualTo("2bb80d537b1da3e38bd30361aa855686bde0eacd7162fef6a25fe97bf527a25b");
        assertThat(hasher.isLegacy(sha)).isTrue();
        assertThat(hasher.matches("secret", sha)).isTrue();
        assertThat(hasher.matches("wrong", sha)).isFalse();
        assertThat(hasher.matches("secret", null)).isFalse();
    }

    @Test
    void defaultCostIsTwelveLikeTheLegacy() {
        assertThat(new BcryptPasswordHasher().hash("x")).startsWith("$2a$12$");
    }
}
