package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.AssignRoleRequest;
import com.orderprocessing.dto.request.UpdateUserRequest;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.dto.response.UserResponse;
import com.orderprocessing.entity.Role;
import com.orderprocessing.entity.User;
import com.orderprocessing.enums.RoleName;
import com.orderprocessing.exception.InvalidOperationException;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.RoleRepository;
import com.orderprocessing.repository.UserRepository;
import com.orderprocessing.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DtoMapper dtoMapper;

    public UserServiceImpl(UserRepository userRepository,
                           RoleRepository roleRepository,
                           DtoMapper dtoMapper) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<UserResponse> listUsers(Pageable pageable) {
        Page<UserResponse> page = userRepository.findAllByOrderByIdAsc(pageable)
                .map(dtoMapper::toUserResponse);
        return PagedResponse.from(page);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long userId) {
        User user = findUser(userId);
        return dtoMapper.toUserResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUser(Long userId, UpdateUserRequest request, Long actingUserId) {
        User user = findUser(userId);
        if (userId.equals(actingUserId) && Boolean.FALSE.equals(request.enabled())) {
            throw new InvalidOperationException("You cannot disable your own SUPER_ADMIN account");
        }
        user.setFullName(request.fullName().trim());
        user.setEnabled(request.enabled());
        return dtoMapper.toUserResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserResponse assignRole(Long userId, AssignRoleRequest request, Long actingUserId) {
        User user = findUser(userId);
        if (userId.equals(actingUserId) && request.role() != RoleName.SUPER_ADMIN) {
            throw new InvalidOperationException("You cannot remove your own SUPER_ADMIN role");
        }
        Role targetRole = roleRepository.findByName(request.role())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + request.role()));
        user.setRole(targetRole);
        return dtoMapper.toUserResponse(userRepository.save(user));
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
    }
}
