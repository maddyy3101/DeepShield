package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos.UserResponse;
import com.deepshield.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps user entities to API response DTOs. */
@Mapper(componentModel = "spring")
public interface UserMapper {

    /** Converts a user entity to its safe public representation. */
    @Mapping(target = "role", expression = "java(user.getRole().getName().name())")
    @Mapping(target = "status", expression = "java(user.getStatus().name())")
    UserResponse toResponse(User user);
}
