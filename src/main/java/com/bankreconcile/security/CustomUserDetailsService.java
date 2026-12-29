package com.bankreconcile.security;

import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

import com.bankreconcile.repository.UserRepository;

@Service
public class CustomUserDetailsService
        implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(
            UserRepository userRepository) {

        this.userRepository = userRepository;
    }

    @Override
    public AccountPrincipal loadUserByUsername(String username)
            throws UsernameNotFoundException {

        com.bankreconcile.model.User user =
                userRepository.findByUsername(username)
                .orElseThrow(() ->
                    new UsernameNotFoundException(
                        "User not found"));

        return new AccountPrincipal(user);
    }
}
