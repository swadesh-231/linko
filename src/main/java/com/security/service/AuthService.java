package com.security.service;

import com.dto.AuthTokens;
import com.dto.LoginRequest;
import com.dto.UserRequest;
import com.dto.UserResponse;

public interface AuthService {
    UserResponse registerUser(UserRequest request);

    AuthTokens login(LoginRequest request);

    AuthTokens refreshToken(String refreshToken);

    void logout(String refreshToken);
}
