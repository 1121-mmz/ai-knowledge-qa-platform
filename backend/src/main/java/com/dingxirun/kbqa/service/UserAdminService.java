package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.common.PageResult;
import com.dingxirun.kbqa.dto.AssignRoleRequest;
import com.dingxirun.kbqa.dto.UpdateUserStatusRequest;
import com.dingxirun.kbqa.entity.Role;
import com.dingxirun.kbqa.entity.User;
import com.dingxirun.kbqa.entity.UserRole;
import com.dingxirun.kbqa.mapper.RoleMapper;
import com.dingxirun.kbqa.mapper.UserMapper;
import com.dingxirun.kbqa.mapper.UserRoleMapper;
import com.dingxirun.kbqa.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final OperationLogService operationLogService;

    public PageResult<UserVO> page(long page, long size, String keyword) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .eq(User::getDeleted, 0)
                .and(keyword != null && !keyword.isBlank(), q -> q
                        .like(User::getUsername, keyword)
                        .or()
                        .like(User::getRealName, keyword))
                .orderByDesc(User::getCreatedAt);
        Page<User> userPage = userMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
        List<UserVO> records = userPage.getRecords().stream()
                .map(user -> new UserVO(user.getUserId(), user.getUsername(), user.getRealName(),
                        user.getEmail(), user.getPhone(), user.getStatus(),
                        userMapper.findRoleCodes(user.getUserId()), user.getCreatedAt()))
                .toList();
        return new PageResult<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal(),
                userPage.getPages(), records);
    }

    public void updateStatus(Long userId, UpdateUserStatusRequest request, Long actorId) {
        User user = requireUser(userId);
        if (actorId.equals(userId) && request.getStatus() == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能停用当前登录账号");
        }
        userMapper.updateStatus(userId, request.getStatus());
        operationLogService.record(actorId, "UPDATE_USER_STATUS", "user",
                String.valueOf(userId), java.util.Map.of("status", request.getStatus()));
    }

    @Transactional
    public void assignRole(Long userId, AssignRoleRequest request, Long actorId) {
        requireUser(userId);
        Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleCode, request.getRoleCode())
                .last("LIMIT 1"));
        if (role == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "角色不存在");
        }
        Long count = userRoleMapper.selectCount(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, userId)
                .eq(UserRole::getRoleId, role.getRoleId()));
        if (count == 0) {
            UserRole userRole = new UserRole();
            userRole.setUserId(userId);
            userRole.setRoleId(role.getRoleId());
            userRole.setCreatedAt(LocalDateTime.now());
            userRoleMapper.insert(userRole);
        }
        operationLogService.record(actorId, "ASSIGN_ROLE", "user",
                String.valueOf(userId), java.util.Map.of("roleCode", request.getRoleCode()));
    }

    public List<Role> roles() {
        return roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getRoleId));
    }

    private User requireUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null || user.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }
}
