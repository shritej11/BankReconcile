package com.bankreconcile.service;

import com.bankreconcile.audit.Auditable;
import com.bankreconcile.enums.AuditAction;

import java.util.List;
import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.authentication.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bankreconcile.dto.*;
import com.bankreconcile.enums.Role;
import com.bankreconcile.model.User;
import com.bankreconcile.repository.UserRepository;

import com.bankreconcile.security.JwtService;
import com.bankreconcile.security.AccountPrincipal;

import com.bankreconcile.exception.DuplicateUserException;
import com.bankreconcile.exception.InvalidFileException;

@Service
public class AuthService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final AuthenticationManager authenticationManager;

    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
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

        var authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                dto.username().trim(),
                dto.password()
            )
        );

        AccountPrincipal user = (AccountPrincipal) authentication.getPrincipal();
        String token = jwtService.generateToken(user);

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

    @Transactional
    @Auditable(AuditAction.UPDATE_USER)
    public UserResponseDTO updateUser(Long id, UpdateUserRequestDTO dto, String actor) {
        // Serialize competing admin changes so two admins cannot disable each other.
        var admins = userRepository.findByRoleOrderByIdAsc(Role.ADMIN);
        if (admins.stream().noneMatch(a -> a.isActive() && a.getUsername().equals(actor))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin access required");
        }
        User target = userRepository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (actor.equals(target.getUsername())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot change your own access");
        }
        if (target.getVersion() != dto.version()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account changed. Refresh and retry.");
        }
        target.setRole(dto.role());
        target.setActive(dto.active());
        return toDTO(userRepository.saveAndFlush(target));
    }

    @Transactional
    @Auditable(AuditAction.CHANGE_PASSWORD)
    public UserResponseDTO changePassword(String username, ChangePasswordDTO dto) {
        User user = userRepository.findByUsername(username).orElseThrow();
        if (!user.isActive() || !passwordEncoder.matches(dto.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (dto.currentPassword().equals(dto.newPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a different password");
        }
        user.setPassword(encodePassword(dto.newPassword()));
        return toDTO(userRepository.saveAndFlush(user));
    }

    private UserResponseDTO createUser(
            String username,
            String password,
            Role role) {

        username = username.trim();

        if (username.length() < 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use at least 3 characters for the username");
        }

        if (userRepository.existsByUsername(username)) {

            throw new DuplicateUserException(
                    "Username already exists");
        }

        return toDTO(userRepository.save(new User(username, encodePassword(password), role)));
    }

    private String encodePassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8)
                .length > 72) {

            throw new InvalidFileException(
                    "Password exceeds BCrypt's 72-byte limit");
        }

        return passwordEncoder.encode(password);
    }

    private UserResponseDTO toDTO(User user) {

        return new UserResponseDTO(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.isActive(),
                user.getVersion()
        );
    }
}
