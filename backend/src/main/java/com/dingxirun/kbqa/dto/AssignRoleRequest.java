package com.dingxirun.kbqa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class AssignRoleRequest {
    @NotBlank(message = "角色不能为空")
    @Pattern(regexp = "ADMIN|KB_ADMIN|USER", message = "角色只能是 ADMIN、KB_ADMIN、USER")
    private String roleCode;
}
