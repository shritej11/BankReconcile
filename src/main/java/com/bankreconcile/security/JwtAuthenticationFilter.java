package com.bankreconcile.security;

import java.io.IOException;

import jakarta.servlet.*;
import jakarta.servlet.http.*;

import org.springframework.security.authentication
    .UsernamePasswordAuthenticationToken;

import org.springframework.security.core.context
    .SecurityContextHolder;

import org.springframework.security.core.userdetails.*;

import org.springframework.security.web.authentication
    .WebAuthenticationDetailsSource;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.JwtException;

@Component
public class JwtAuthenticationFilter
        extends OncePerRequestFilter {

    private final JwtService jwtService;

    private final CustomUserDetailsService userDetailsService;
    private final SessionStore sessions;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            CustomUserDetailsService userDetailsService, SessionStore sessions) {

        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader =
                request.getHeader("Authorization");

        if (authHeader == null
                || !authHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {

            var claims = jwtService.extractAllClaims(token);
            String username = claims.getSubject();
            String sid = claims.get("sid", String.class);

            if (username != null && sid != null &&
                SecurityContextHolder.getContext()
                        .getAuthentication() == null) {

                AccountPrincipal userDetails =
                        userDetailsService
                        .loadUserByUsername(username);

                var sessionId = java.util.UUID.fromString(sid);
                if (jwtService.isTokenValid(claims, userDetails) && sessions.active(sessionId, userDetails)) {
                    request.setAttribute("sessionId", sessionId);
                    userDetails.eraseCredentials();

                    UsernamePasswordAuthenticationToken
                        authentication =
                            new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                            );

                    authentication.setDetails(
                        new WebAuthenticationDetailsSource()
                            .buildDetails(request)
                    );

                    SecurityContextHolder.getContext()
                            .setAuthentication(authentication);
                }
            }

        } catch (JwtException |
                 IllegalArgumentException |
                 UsernameNotFoundException e) {

            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
