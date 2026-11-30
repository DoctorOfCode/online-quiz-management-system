package com.quiz.controller;

import com.quiz.dto.ApiResponse;
import com.quiz.dto.AuthRequest;
import com.quiz.dto.AuthResponse;
import com.quiz.dto.RegisterRequest;
import com.quiz.dto.SystemSettingsDto;
import com.quiz.dto.UserDto;
import com.quiz.service.AuthService;
import com.quiz.service.SystemSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SystemSettingsService systemSettingsService;

    public AuthController(AuthService authService, SystemSettingsService systemSettingsService) {
        this.authService = authService;
        this.systemSettingsService = systemSettingsService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody AuthRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> getCurrentUser() {
        UserDto userDto = authService.getCurrentUserDto();
        return ResponseEntity.ok(ApiResponse.success("Current user profile retrieved", userDto));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<SystemSettingsDto>> getPublicSettings() {
        SystemSettingsDto settings = systemSettingsService.getSettings();
        return ResponseEntity.ok(ApiResponse.success("Public platform settings retrieved", settings));
    }
}
