package com.bankreconcile.security;

import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private final SecretKey key;
    private final long expiration;

    public JwtService(@Value("${jwt.secret}") String secret, @Value("${jwt.expiration:900000}") long ttl) {
        key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        if (ttl<=0) throw new IllegalArgumentException("Invalid access token lifetime");
        expiration = ttl;
    }

    public String generateToken(AccountPrincipal userDetails, java.util.UUID sessionId) {

        return Jwts.builder()
                .subject(userDetails.getUsername())
                .id(java.util.UUID.randomUUID().toString())
                .claim("sid", sessionId.toString())
                .claim("version", userDetails.getVersion())
                .issuedAt(new Date())
                .expiration(
                    new Date(System.currentTimeMillis()
                            + expiration)
                )
                .signWith(key)
                .compact();
    }

    public boolean isTokenValid(
            Claims claims,
            AccountPrincipal userDetails) {

        return userDetails.isEnabled()
                && Long.valueOf(userDetails.getVersion()).equals(claims.get("version", Long.class))
                && claims.getSubject()
                    .equals(userDetails.getUsername())

                && claims.getExpiration()
                    .after(new Date());
    }

    public Claims extractAllClaims(String token) {

        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

}
