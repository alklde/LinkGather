package com.linkgather.user.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.user.entity.User;
import com.linkgather.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 平台管理员权限。
 *
 * <p>角色存在 t_user.role，管理员账号由初始化 SQL 写入；每次校验查一次主键，
 * 对管理端这种低频接口可以接受，不做额外缓存，避免"改了角色但缓存没失效"。</p>
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    public static final int ROLE_USER = 0;
    public static final int ROLE_ADMIN = 1;

    private final UserMapper userMapper;

    public void requireAdmin(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null || user.getRole() == null || user.getRole() != ROLE_ADMIN) {
            throw new BizException(ResultCode.FORBIDDEN, "需要平台管理员权限");
        }
    }

    public long countUsers() {
        Long count = userMapper.selectCount(null);
        return count == null ? 0 : count;
    }
}
