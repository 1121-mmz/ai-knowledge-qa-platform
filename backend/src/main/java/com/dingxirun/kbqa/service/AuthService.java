package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.dto.LoginRequest;
import com.dingxirun.kbqa.dto.RegisterRequest;
import com.dingxirun.kbqa.entity.Role;
import com.dingxirun.kbqa.entity.User;
import com.dingxirun.kbqa.entity.UserRole;
import com.dingxirun.kbqa.mapper.RoleMapper;
import com.dingxirun.kbqa.mapper.UserMapper;
import com.dingxirun.kbqa.mapper.UserRoleMapper;
import com.dingxirun.kbqa.security.UserPrincipal;
import com.dingxirun.kbqa.vo.AuthVO;
import com.dingxirun.kbqa.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final com.dingxirun.kbqa.security.JwtService jwtService;

    @Transactional
    public AuthVO register(RegisterRequest request) {
        User existing = userMapper.findByUsername(request.getUsername());
        if (existing != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名已存在");
        }
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRealName(StringUtils.hasText(request.getRealName())
                ? request.getRealName() : request.getUsername());
        user.setEmail(StringUtils.hasText(request.getEmail()) ? request.getEmail() : null);
        user.setPhone(StringUtils.hasText(request.getPhone()) ? request.getPhone() : null);
        user.setStatus(1);
        user.setDeleted(0);
        userMapper.insert(user);

        Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleCode, "USER")
                .last("LIMIT 1"));
        if (role == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "系统缺少 USER 角色初始化数据");
        }
        UserRole userRole = new UserRole();
        userRole.setUserId(user.getUserId());
        userRole.setRoleId(role.getRoleId());
        userRole.setCreatedAt(LocalDateTime.now());
        userRoleMapper.insert(userRole);

        List<String> roles = List.of("USER");
        String token = jwtService.issue(user.getUserId(), user.getUsername(), roles);
        return new AuthVO(user.getUserId(), user.getUsername(), user.getRealName(),
                roles, token, 7200);
    }

    public AuthVO login(LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername());
        if (user == null || user.getStatus() == 0
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        List<String> roles = userMapper.findRoleCodes(user.getUserId());
        String token = jwtService.issue(user.getUserId(), user.getUsername(), roles);
        return new AuthVO(user.getUserId(), user.getUsername(), user.getRealName(),
                roles, token, 7200);
    }

    public UserVO me(UserPrincipal principal) {
        User user = userMapper.selectById(principal.userId());
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return new UserVO(user.getUserId(), user.getUsername(), user.getRealName(),
                user.getEmail(), user.getPhone(), user.getStatus(),
                userMapper.findRoleCodes(user.getUserId()), user.getCreatedAt());
    }
}
