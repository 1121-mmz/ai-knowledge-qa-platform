package com.dingxirun.kbqa.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dingxirun.kbqa.common.PageResult;
import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.entity.OperationLog;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.service.OperationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "运维查询")
@RestController
@RequestMapping("/api/ops")
@RequireRole("ADMIN")
@RequiredArgsConstructor
public class OpsController {

    private final OperationLogService operationLogService;

    @Operation(summary = "分页查询操作日志")
    @GetMapping("/logs")
    public Result<PageResult<OperationLog>> logs(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String operation) {
        Page<OperationLog> result = operationLogService.page(page, size, operation);
        return Result.ok(PageResult.from(result));
    }
}
