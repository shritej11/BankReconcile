package com.bankreconcile.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.bankreconcile.security.CustomUserDetailsService;
import com.bankreconcile.security.JwtAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtFilter,
            DaoAuthenticationProvider provider)
            throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session
                        -> session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/forgot",
                                "/api/auth/reset",
                                "/api/auth/verify-email",
                                "/actuator/health", "/actuator/health/**",
                                "/health"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/api/auth/password").authenticated()
                        .requestMatchers("/api/auth/sessions", "/api/auth/sessions/*",
                                "/api/auth/recovery", "/api/auth/logout").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/audit-logs", "/api/reports/AUDIT/**")
                        .hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/reports/**")
                        .hasAnyRole("ADMIN", "ANALYST", "MANAGER")
                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/transactions/**"
                        ).hasRole("ADMIN")
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/transactions/**",
                                "/api/files/**",
                                "/api/reconciliation/run",
                                "/api/reconciliation/batches"
                        ).hasAnyRole("ADMIN", "ANALYST")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/transactions/**"
                        ).hasAnyRole("ADMIN", "ANALYST")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/transactions/**",
                                "/api/imports/**",
                                "/api/reconciliation/history/**",
                                "/api/reconciliation/batches/**"
                        ).hasAnyRole(
                                "ADMIN", "ANALYST", "MANAGER"
                        )
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/disputes"
                        ).hasAnyRole("ADMIN", "ANALYST")
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/disputes/*/investigate"
                        ).hasAnyRole("ADMIN", "ANALYST")
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/disputes/*/resolve"
                        ).hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/disputes",
                                "/api/disputes/**"
                        ).hasAnyRole("ADMIN", "ANALYST", "MANAGER")
                        .requestMatchers(
                                HttpMethod.GET, "/api/analytics/**"
                        ).hasAnyRole("ADMIN", "ANALYST", "MANAGER")
                        .anyRequest().denyAll()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(
                                (request, response, ex) -> {

                                    response.setStatus(401);
                                    response.setContentType(
                                            "application/json");

                                    response.getWriter().write(
                                            "{\"status\":401,"
                                            + "\"message\":\"Authentication required\"}"
                                    );
                                }
                        )
                        .accessDeniedHandler(
                                (request, response, ex) -> {

                                    response.setStatus(403);
                                    response.setContentType(
                                            "application/json");

                                    response.getWriter().write(
                                            "{\"status\":403,"
                                            + "\"message\":\"Access denied\"}"
                                    );
                                }
                        )
                )
                .authenticationProvider(provider)
                .addFilterBefore(
                        jwtFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            CustomUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {

        DaoAuthenticationProvider provider
                = new DaoAuthenticationProvider(
                        userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration)
            throws Exception {

        return configuration.getAuthenticationManager();
    }
}
