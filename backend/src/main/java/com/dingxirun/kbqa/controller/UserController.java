package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.PageResult;
import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.dto.AssignRoleRequest;
import com.dingxirun.kbqa.dto.UpdateUserStatusRequest;
import com.dingxirun.kbqa.entity.Role;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.security.UserContext;
import com.dingxirun.kbqa.service.UserAdminService;
import com.dingxirun.kbqa.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "用户与角色管理")
@RestController
@RequestMapping("/api")
@RequireRole("ADMIN")
@RequiredArgsConstructor
public class UserController {

    private final UserAdminService userAdminService;

    @Operation(summary = "分页查询用户")
    @GetMapping("/users")
    public Result<PageResult<UserVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword) {
        return Result.ok(userAdminService.page(page, size, keyword));
    }

    @Operation(summary = "启用或停用用户")
    @PutMapping("/users/{userId}/status")
    public Result<Void> updateStatus(@PathVariable Long userId,
                                     @Valid @RequestBody UpdateUserStatusRequest request) {
        userAdminService.updateStatus(userId, request, UserContext.userId());
        return Result.ok();
    }

    @Operation(summary = "给用户增加角色")
    @PutMapping("/users/{userId}/roles")
    public Result<Void> assignRole(@PathVariable Long userId,
                                   @Valid @RequestBody AssignRoleRequest request) {
        userAdminService.assignRole(userId, request, UserContext.userId());
        return Result.ok();
    }

    @Operation(summary = "查询角色字典")
    @GetMapping({"/roles", "/users/roles"})
    public Result<List<Role>> roles() {
        return Result.ok(userAdminService.roles());
    }
}
