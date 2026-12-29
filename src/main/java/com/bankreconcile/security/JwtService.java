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

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    public String generateToken(AccountPrincipal userDetails) {

        return Jwts.builder()
                .subject(userDetails.getUsername())
                .claim("version", userDetails.getVersion())
                .issuedAt(new Date())
                .expiration(
                    new Date(System.currentTimeMillis()
                            + expiration)
                )
                .signWith(getSigningKey())
                .compact();
    }

    public String extractUsername(String token) {

        return extractAllClaims(token).getSubject();
    }

    public boolean isTokenValid(
            String token,
            AccountPrincipal userDetails) {

        Claims claims = extractAllClaims(token);

        return userDetails.isEnabled()
                && Long.valueOf(userDetails.getVersion()).equals(claims.get("version", Long.class))
                && claims.getSubject()
                    .equals(userDetails.getUsername())

                && claims.getExpiration()
                    .after(new Date());
    }

    private Claims extractAllClaims(String token) {

        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey getSigningKey() {

        byte[] keyBytes =
                Decoders.BASE64.decode(secret);

        return Keys.hmacShaKeyFor(keyBytes);
    }
}
