package com.deiconnect.iam.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.iam.dto.AdminCreateUserRequest;
import com.deiconnect.iam.dto.AdminUpdateUserRequest;
import com.deiconnect.iam.dto.UpdateProfileRequest;
import com.deiconnect.iam.dto.UserResponse;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import com.deiconnect.iam.mapper.UserMapper;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.security.DeiUserPrincipal;
import com.deiconnect.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogWriter auditLogWriter;

   

    @Transactional
    public UserResponse adminCreate(AdminCreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email already registered: " + request.email());
        }
        if (userRepository.existsByEmployeeId(request.employeeId())) {
            throw new ConflictException("EmployeeID already registered: " + request.employeeId());
        }

        User user = User.builder()
                .employeeId(request.employeeId())
                .name(request.name())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(request.role())
                .departmentId(request.departmentId())
                .departmentName(request.departmentName())
                .gradeId(request.gradeId())
                .status(request.status() == null ? UserStatus.ACTIVE : request.status())
                .build();

        user = userRepository.save(user);
        auditLogWriter.record("ADMIN_CREATE_USER", "User", user.getId());
        return userMapper.toResponse(user);
    }



    @Transactional(readOnly = true)
    public UserResponse getCurrentProfile() {
        return userMapper.toResponse(loadCurrentUser());
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        DeiUserPrincipal principal = SecurityUtils.requireCurrentPrincipal();
       
        if (principal.getRole() == Role.EMPLOYEE && !principal.getId().equals(id)) {
            throw new ForbiddenOperationException("You may only access your own profile");
        }
        return userMapper.toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(Role role, Pageable pageable) {
        Page<User> page = (role == null)
                ? userRepository.findAll(pageable)
                : userRepository.findByRole(role, pageable);
        return page.map(userMapper::toResponse);
    }

    
    @Transactional
    public UserResponse updateCurrentProfile(UpdateProfileRequest request) {
        User user = loadCurrentUser();
        applyEmailChange(user, request.email());
        user.setName(request.name());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user = userRepository.save(user);
        auditLogWriter.record("UPDATE_PROFILE", "User", user.getId());
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse adminUpdate(Long id, AdminUpdateUserRequest request) {
        User user = findOrThrow(id);
        applyEmailChange(user, request.email());
        user.setName(request.name());
        user.setRole(request.role());
        user.setStatus(request.status());
        user.setDepartmentId(request.departmentId());
        user.setDepartmentName(request.departmentName());
        user.setGradeId(request.gradeId());
        user = userRepository.save(user);
        auditLogWriter.record("ADMIN_UPDATE_USER", "User", user.getId());
        return userMapper.toResponse(user);
    }

   
    @Transactional
    public void deactivate(Long id) {
        User user = findOrThrow(id);
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        auditLogWriter.record("ADMIN_DEACTIVATE_USER", "User", user.getId());
    }

   

    private User loadCurrentUser() {
        Long id = SecurityUtils.getCurrentUserId();
        return findOrThrow(id);
    }

    private User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    private void applyEmailChange(User user, String newEmail) {
        if (!user.getEmail().equalsIgnoreCase(newEmail) && userRepository.existsByEmail(newEmail)) {
            throw new ConflictException("Email already in use: " + newEmail);
        }
        user.setEmail(newEmail);
    }
}
