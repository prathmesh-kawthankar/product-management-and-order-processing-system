package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.LoginRequest;
import com.orderprocessing.dto.request.RegisterRequest;
import com.orderprocessing.dto.response.AuthResponse;
import com.orderprocessing.dto.response.UserResponse;
import com.orderprocessing.entity.Role;
import com.orderprocessing.entity.User;
import com.orderprocessing.enums.RoleName;
import com.orderprocessing.exception.DuplicateResourceException;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.RoleRepository;
import com.orderprocessing.repository.UserRepository;
import com.orderprocessing.security.AuthenticatedUser;
import com.orderprocessing.security.JwtTokenService;
import com.orderprocessing.service.AuthService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;
    private final DtoMapper dtoMapper;

    public AuthServiceImpl(UserRepository userRepository,
                           RoleRepository roleRepository,
                           PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager,
                           JwtTokenService jwtTokenService,
                           DtoMapper dtoMapper) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtTokenService = jwtTokenService;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account with email '" + normalizedEmail + "' already exists");
        }
        Role userRole = roleRepository.findByName(RoleName.USER)
                .orElseThrow(() -> new IllegalStateException("Default USER role is missing"));

        User user = new User(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                userRole
        );
        User saved = userRepository.save(user);
        String token = jwtTokenService.generateToken(new AuthenticatedUser(saved));
        return new AuthResponse("Bearer", token, jwtTokenService.getExpirationMs(), dtoMapper.toUserResponse(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        String token = jwtTokenService.generateToken(principal);
        return new AuthResponse("Bearer", token, jwtTokenService.getExpirationMs(), dtoMapper.toUserResponse(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUserProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return dtoMapper.toUserResponse(user);
    }
}
