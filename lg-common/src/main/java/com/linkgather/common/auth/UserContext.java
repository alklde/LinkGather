package com.linkgather.common.auth;

/**
 * 当前登录用户上下文，由 AuthInterceptor 写入、请求结束后清理。
 */
public final class UserContext {

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(Long userId) {
        CURRENT.set(userId);
    }

    public static Long get() {
        return CURRENT.get();
    }

    public static Long require() {
        Long id = CURRENT.get();
        if (id == null) {
            throw new com.linkgather.common.exception.BizException(com.linkgather.common.api.ResultCode.UNAUTHORIZED);
        }
        return id;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
