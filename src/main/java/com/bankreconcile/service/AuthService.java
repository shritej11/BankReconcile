package com.bankreconcile.service;

import com.bankreconcile.audit.Auditable;
import com.bankreconcile.enums.AuditAction;

import java.util.List;
import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.authentication.*;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bankreconcile.dto.*;
import com.bankreconcile.enums.Role;
import com.bankreconcile.model.User;
import com.bankreconcile.repository.UserRepository;

import com.bankreconcile.security.JwtService;
import com.bankreconcile.security.CustomUserDetailsService;

import com.bankreconcile.exception.DuplicateUserException;
import com.bankreconcile.exception.InvalidFileException;

@Service
public class AuthService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final AuthenticationManager authenticationManager;

    private final JwtService jwtService;

    private final CustomUserDetailsService userDetailsService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            CustomUserDetailsService userDetailsService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Transactional
    @Auditable(AuditAction.REGISTER)
    public UserResponseDTO register(RegisterRequestDTO dto) {

        return createUser(
                dto.username(),
                dto.password(),
                Role.ANALYST
        );
    }

    @Auditable(AuditAction.LOGIN)
    public AuthResponseDTO login(LoginRequestDTO dto) {

        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                dto.username().trim(),
                dto.password()
            )
        );

        UserDetails userDetails =
                userDetailsService.loadUserByUsername(
                    dto.username().trim());

        User user = userRepository
                .findByUsername(userDetails.getUsername())
                .orElseThrow();

        String token = jwtService.generateToken(userDetails);

        return new AuthResponseDTO(
                token,
                "Bearer",
                user.getUsername(),
                user.getRole()
        );
    }

    @Transactional
    @Auditable(AuditAction.CREATE_USER)
    public UserResponseDTO createUserByAdmin(
            CreateUserRequestDTO dto) {

        return createUser(
                dto.username(),
                dto.password(),
                dto.role()
        );
    }

    @Transactional(readOnly = true)
    public List<UserResponseDTO> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(this::toDTO)
                .toList();
    }

    private UserResponseDTO createUser(
            String username,
            String password,
            Role role) {

        username = username.trim();

        if (userRepository.existsByUsername(username)) {

            throw new DuplicateUserException(
                    "Username already exists");
        }

        if (password.getBytes(StandardCharsets.UTF_8)
                .length > 72) {

            throw new InvalidFileException(
                    "Password exceeds BCrypt's 72-byte limit");
        }

        User user = new User(
                username,
                passwordEncoder.encode(password),
                role
        );

        return toDTO(userRepository.save(user));
    }

    private UserResponseDTO toDTO(User user) {

        return new UserResponseDTO(
                user.getId(),
                user.getUsername(),
                user.getRole()
        );
    }
}