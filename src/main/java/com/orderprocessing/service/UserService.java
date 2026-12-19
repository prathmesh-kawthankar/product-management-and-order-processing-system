package com.orderprocessing.service;

import com.orderprocessing.dto.request.AssignRoleRequest;
import com.orderprocessing.dto.request.UpdateUserRequest;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.dto.response.UserResponse;
import org.springframework.data.domain.Pageable;

public interface UserService {

    PagedResponse<UserResponse> listUsers(Pageable pageable);

    UserResponse getUserById(Long userId);

    UserResponse updateUser(Long userId, UpdateUserRequest request, Long actingUserId);

    UserResponse assignRole(Long userId, AssignRoleRequest request, Long actingUserId);
}
