package com.nhlstenden.fleetmaster.account.dto;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserProfile user)
{

    public record UserProfile(
            Integer id,
            String email,
            String fullName,
            String role,
            Integer companyId,
            String companyName)
    {

        public static UserProfile from(UserAccount user)
        {
            return new UserProfile(user.getId(), user.getEmail(), user.getFullName(),
                    user.getRole().getCode(), user.getCompany().getId(), user.getCompany().getName());
        }
    }
}
