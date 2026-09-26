package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.UserResponse;
import com.deepshield.entity.User;

/** Maps user entities to API response DTOs. */
public interface UserMapper {

    /** Converts a user entity to its safe public representation. */
    UserResponse toResponse(User user);
}
