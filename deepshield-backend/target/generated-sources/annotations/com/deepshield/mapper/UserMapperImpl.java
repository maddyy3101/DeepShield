package com.deepshield.mapper;

import com.deepshield.dto.ApiDtos;
import com.deepshield.entity.User;
import java.time.Instant;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-08-20T00:39:09+0530",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.100.v20260624-0231, environment: Java 21.0.11 (Eclipse Adoptium)"
)
@Component
public class UserMapperImpl implements UserMapper {

    @Override
    public ApiDtos.UserResponse toResponse(User user) {
        if ( user == null ) {
            return null;
        }

        UUID id = null;
        String name = null;
        String email = null;
        String designation = null;
        String organization = null;
        Instant createdAt = null;

        id = user.getId();
        name = user.getName();
        email = user.getEmail();
        designation = user.getDesignation();
        organization = user.getOrganization();
        createdAt = user.getCreatedAt();

        String role = user.getRole().getName().name();
        String status = user.getStatus().name();

        ApiDtos.UserResponse userResponse = new ApiDtos.UserResponse( id, name, email, designation, organization, role, status, createdAt );

        return userResponse;
    }
}
