package com.personalfinancehub.user.api;

import com.personalfinancehub.security.AppUserDetails;
import com.personalfinancehub.user.domain.UserAccount;
import java.util.UUID;

public record UserResponse(UUID id, String email, String displayName) {

    public static UserResponse from(UserAccount user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName());
    }

    public static UserResponse from(AppUserDetails details) {
        return new UserResponse(details.getId(), details.getEmail(), details.getDisplayName());
    }
}
