package com.codehows.taelimbe.user.dto;

import com.codehows.taelimbe.user.constant.Role;
import com.codehows.taelimbe.user.entity.User;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class UserResponse {

    private Long userId;
    private String loginId;
    private String name;
    private String phone;
    private String email;
    private Role role;
    private Long storeId;

    public static UserResponse from(User user) {
        return UserResponse.builder()
                .userId(user.getId())
                .loginId(user.getLoginId())
                .name(user.getName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .role(user.getRole())
                .storeId(user.getStore() != null ? user.getStore().getStoreId() : null)
                .build();
    }
}
