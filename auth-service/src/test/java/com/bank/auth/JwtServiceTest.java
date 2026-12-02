package com.bank.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private static final String SECRET = "unit-test-secret-unit-test-secret-123";
    private final JwtService jwt = new JwtService(SECRET, 60);

    private User user() {
        User u = new User("alice", "hash");
        ReflectionTestUtils.setField(u, "id", 42L);
        return u;
    }

    private SecretKey key(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void tokenCarriesUserIdAndUsername() {
        String token = jwt.generate(user());
        Claims claims = Jwts.parser().verifyWith(key(SECRET)).build().parseSignedClaims(token).getPayload();
        assertEquals("42", claims.getSubject());
        assertEquals("alice", claims.get("username", String.class));
    }

    @Test
    void tokenIsSignedWithHs256AndExpiresInFuture() {
        String token = jwt.generate(user());
        var jws = Jwts.parser().verifyWith(key(SECRET)).build().parseSignedClaims(token);
        assertEquals("HS256", jws.getHeader().getAlgorithm());
        assertTrue(jws.getPayload().getExpiration().after(new Date()));
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = jwt.generate(user());
        SecretKey other = key("another-secret-another-secret-another-1");
        assertThrows(JwtException.class,
                () -> Jwts.parser().verifyWith(other).build().parseSignedClaims(token));
    }
}
