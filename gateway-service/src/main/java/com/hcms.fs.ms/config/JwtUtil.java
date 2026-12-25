package com.hcms.fs.ms.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Checks the login tokens that auth-service signs. */
@Component
public class JwtUtil {

    private final JwtParser parser;

    public JwtUtil(@Value("${jwt.secret}") String secret) {
        // auth-service decodes the secret the same way before it signs.
        this.parser = Jwts.parserBuilder()
                .setSigningKey(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)))
                .build();
    }

    /** Empty if the token is forged, damaged or expired. */
    public Optional<Claims> read(String token) {
        try {
            return Optional.of(parser.parseClaimsJws(token).getBody());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
