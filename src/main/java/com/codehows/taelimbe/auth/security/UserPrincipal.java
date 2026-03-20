package com.codehows.taelimbe.auth.security;

import java.io.Serializable;

public record UserPrincipal(
        Long userId,
        String username,
        String role,
        Long storeId
) implements Serializable {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isManager() {
        return "MANAGER".equals(role);
    }

    public boolean isAdminOrManager() {
        return isAdmin() || isManager();
    }

    public boolean canAccessStore(Long targetStoreId) {
        if (isAdmin()) return true;
        return storeId != null && storeId.equals(targetStoreId);
    }
}
