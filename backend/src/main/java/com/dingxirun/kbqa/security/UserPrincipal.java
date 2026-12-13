package com.dingxirun.kbqa.security;

import java.util.Set;

public record UserPrincipal(Long userId, String username, Set<String> roles) {

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean hasAnyRole(String... expected) {
        for (String role : expected) {
            if (roles.contains(role)) {
                return true;
            }
        }
        return false;
    }
}
