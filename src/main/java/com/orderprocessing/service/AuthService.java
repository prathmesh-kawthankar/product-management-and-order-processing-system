package com.orderprocessing.service;

import com.orderprocessing.dto.request.LoginRequest;
import com.orderprocessing.dto.request.RegisterRequest;
import com.orderprocessing.dto.response.AuthResponse;
import com.orderprocessing.dto.response.UserResponse;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    UserResponse getCurrentUserProfile(Long userId);
}
