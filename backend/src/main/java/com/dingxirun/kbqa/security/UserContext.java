package com.dingxirun.kbqa.security;

import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;

public final class UserContext {

    private static final ThreadLocal<UserPrincipal> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(UserPrincipal principal) {
        HOLDER.set(principal);
    }

    public static UserPrincipal current() {
        UserPrincipal principal = HOLDER.get();
        if (principal == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return principal;
    }

    public static Long userId() {
        return current().userId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
