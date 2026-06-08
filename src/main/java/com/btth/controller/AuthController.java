package com.btth.controller;

import com.btth.dto.*;
import com.btth.model.RefreshToken;
import com.btth.model.User;
import com.btth.repository.UserRepository;
import com.btth.security.JwtTokenProvider;
import com.btth.service.RefreshTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @PostMapping("/login")
    public ResponseEntity<JwtRes> login(@RequestBody LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("User info incorrect"));

        String jwtAccessToken = jwtTokenProvider.generateToken(user.getUsername());

        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());

        JwtRes response = new JwtRes();
        response.setAccessToken(jwtAccessToken);
        response.setRefreshToken(refreshToken.getToken());
        response.setFullName(user.getFullName());
        response.setRole(user.getRole());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<TokenRefreshResponse> refreshToken(@RequestBody TokenRefreshRequest request) {
        return refreshTokenService.findByToken(request.getRefreshToken())
                .map(refreshTokenService::verifyExpiration)
                .map(RefreshToken::getUser)
                .map(user -> {
                    String newAccessToken = jwtTokenProvider.generateToken(user.getUsername());

                    TokenRefreshResponse response = new TokenRefreshResponse();
                    response.setAccessToken(newAccessToken);
                    response.setRefreshToken(request.getRefreshToken());
                    return ResponseEntity.ok(response);
                })
                .orElseThrow(() -> new RuntimeException("Refresh token is not in database"));
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found in context"));

        refreshTokenService.deleteByUser(user);
        return ResponseEntity.ok("Successfully Logged out and revoked tokens");
    }
}