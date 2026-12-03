package com.balaji.shoppinghub_backend.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.balaji.shoppinghub_backend.dto.AuthResponse;
import com.balaji.shoppinghub_backend.dto.LoginRequest;
import com.balaji.shoppinghub_backend.dto.RegisterRequest;
import com.balaji.shoppinghub_backend.dto.UserResponse;
import com.balaji.shoppinghub_backend.entity.Role;
import com.balaji.shoppinghub_backend.entity.User;
import com.balaji.shoppinghub_backend.exception.ApiException;
import com.balaji.shoppinghub_backend.repository.UserRepository;
import com.balaji.shoppinghub_backend.security.JwtUtil;

@Service
public class UserService {

    /** Same message for "no such user" and "wrong password" so attackers cannot discover accounts. */
    static final String BAD_CREDENTIALS = "Invalid username/email or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public UserResponse register(RegisterRequest req) {
        Role role = req.role() == null ? Role.USER : req.role();
        if (role == Role.ADMIN) {
            throw ApiException.forbidden("Admin accounts cannot be self-registered");
        }
        String username = req.username().trim();
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByUsername(username)) {
            throw ApiException.conflict("Username already exists");
        }
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Email already exists");
        }
        User user = new User(username, email, passwordEncoder.encode(req.password()), role);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String identifier = req.usernameOrEmail().trim();
        User user = userRepository.findByUsername(identifier)
                .or(() -> userRepository.findByEmail(identifier.toLowerCase()))
                .orElseThrow(() -> ApiException.unauthorized(BAD_CREDENTIALS));

        if (!passwordEncoder.matches(req.password(), user.getPassword())) {
            throw ApiException.unauthorized(BAD_CREDENTIALS);
        }
        return new AuthResponse(jwtUtil.generateToken(user), user.getId(), user.getUsername(),
                user.getRole().name(), jwtUtil.getExpirationMs());
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return userRepository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listAll() {
        return userRepository.findAllByOrderByIdAsc().stream().map(UserResponse::from).toList();
    }
}
