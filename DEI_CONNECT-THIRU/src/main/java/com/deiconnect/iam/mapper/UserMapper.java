package com.deiconnect.iam.mapper;

import com.deiconnect.iam.dto.UserResponse;
import com.deiconnect.iam.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmployeeId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getDepartmentId(),
                user.getDepartmentName(),
                user.getGradeId(),
                user.getStatus(),
                user.getCreatedDate(),
                user.getLastModifiedDate());
    }
}
