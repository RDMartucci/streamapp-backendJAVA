package com.streamapp.streamappbackend.service.streaming;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;

@Component
public class PlaybackReportTokenService {

    private static final String CLAIM_PURPOSE = "purpose";
    private static final String CLAIM_SESSION_ID = "sessionId";
    private final SecretKey key;

    public PlaybackReportTokenService(@Value("${app.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generate(String username, String sessionId) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + Duration.ofDays(2).toMillis());
        return Jwts.builder()
                .subject(username)
                .claim(CLAIM_PURPOSE, "playback-report")
                .claim(CLAIM_SESSION_ID, sessionId)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();
    }

    public ReportToken parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!"playback-report".equals(claims.get(CLAIM_PURPOSE, String.class))) {
                throw new IllegalArgumentException("Token de reporte inválido");
            }
            return new ReportToken(claims.getSubject(), claims.get(CLAIM_SESSION_ID, String.class));
        } catch (Exception e) {
            throw new IllegalArgumentException("Token de reporte inválido o expirado", e);
        }
    }

    public record ReportToken(String username, String sessionId) {
    }
}
