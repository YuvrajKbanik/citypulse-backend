package com.citypulse.backend.auth.service;

import com.citypulse.backend.auth.dto.*;
import com.citypulse.backend.auth.entity.User;
import com.citypulse.backend.auth.entity.UserRole;
import com.citypulse.backend.auth.repository.UserRepository;
import com.citypulse.backend.common.exception.DuplicateEmailException;
import com.citypulse.backend.common.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateEmailException(request.email());
        }

        User user = new User(
                request.name(),
                request.email(),
                request.phone(),
                passwordEncoder.encode(request.password()),
                UserRole.CITIZEN
        );

        User saved = userRepository.save(user);

        return new RegisterResponse(
                saved.getId(),
                saved.getName(),
                saved.getEmail(),
                saved.getRole().name(),
                saved.getCreatedAt()
        );
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!user.isActive()) {
            throw new BadCredentialsException("Account is deactivated");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        String accessToken = jwtService.generateAccessToken(user.getId(), user.getRole().name(), user.getName());
        String refreshToken = jwtService.generateRefreshToken(user.getId());

        return new LoginResponse(
                accessToken,
                refreshToken,
                new LoginResponse.UserInfo(user.getId(), user.getName(), user.getRole().name())
        );
    }

    public RefreshResponse refresh(RefreshRequest request) {
        String token = request.refreshToken();

        if (!jwtService.isValidToken(token) || !jwtService.isRefreshToken(token)) {
            throw new BadCredentialsException("Invalid refresh token");
        }

        var userId = jwtService.getUserId(token);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("User not found"));

        if (!user.isActive()) {
            throw new BadCredentialsException("Account is deactivated");
        }

        String newAccessToken = jwtService.generateAccessToken(user.getId(), user.getRole().name(), user.getName());
        String newRefreshToken = jwtService.generateRefreshToken(user.getId());

        return new RefreshResponse(newAccessToken, newRefreshToken);
    }
}
