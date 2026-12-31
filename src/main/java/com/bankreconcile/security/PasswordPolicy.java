package com.bankreconcile.security;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PasswordPolicy {
    private PasswordPolicy() {}
    private static final Set<String> COMMON = Set.of("123456789012345", "1234567890123456",
            "password12345678", "qwertyuiopasdfgh", "passwordpassword", "bankreconcile123");

    public static void check(String value, String username) {
        String lower = value.strip().toLowerCase(Locale.ROOT);
        if (value.codePointCount(0,value.length()) < 15 || value.getBytes(StandardCharsets.UTF_8).length > 72
                || lower.equals(username.toLowerCase(Locale.ROOT)) || COMMON.contains(lower)
                || lower.codePoints().distinct().limit(4).count() < 4) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Choose an uncommon passphrase with at least 15 characters and at most 72 UTF-8 bytes.");
        }
    }
}
