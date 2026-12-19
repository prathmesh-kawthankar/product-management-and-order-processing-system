package com.orderprocessing.controller;

import com.orderprocessing.dto.request.AssignRoleRequest;
import com.orderprocessing.dto.request.UpdateUserRequest;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.dto.response.UserResponse;
import com.orderprocessing.security.SecurityUtils;
import com.orderprocessing.service.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/super-admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminUserController {

    private final UserService userService;
    private final SecurityUtils securityUtils;

    public SuperAdminUserController(UserService userService, SecurityUtils securityUtils) {
        this.userService = userService;
        this.securityUtils = securityUtils;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<UserResponse>> listUsers(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(userService.listUsers(pageable));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getUser(@PathVariable Long userId) {
        return ResponseEntity.ok(userService.getUserById(userId));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long userId,
                                                   @Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(userService.updateUser(userId, request, securityUtils.getCurrentUserId()));
    }

    @PutMapping("/{userId}/role")
    public ResponseEntity<UserResponse> assignRole(@PathVariable Long userId,
                                                   @Valid @RequestBody AssignRoleRequest request) {
        return ResponseEntity.ok(userService.assignRole(userId, request, securityUtils.getCurrentUserId()));
    }
}
