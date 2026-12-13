package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.service.StatsService;
import com.dingxirun.kbqa.vo.StatsOverviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "统计")
@RestController
@RequestMapping("/api/stats")
@RequireRole({"ADMIN", "KB_ADMIN"})
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "平台总览与命中率")
    @GetMapping("/overview")
    public Result<StatsOverviewVO> overview() {
        return Result.ok(statsService.overview());
    }

    @Operation(summary = "每日提问与拒答趋势")
    @GetMapping("/daily-asks")
    public Result<List<Map<String, Object>>> dailyAsks(
            @RequestParam(defaultValue = "7") int days) {
        return Result.ok(statsService.dailyAsks(days));
    }

    @Operation(summary = "文档状态分布")
    @GetMapping("/document-status")
    public Result<Map<String, Long>> documentStatus() {
        return Result.ok(statsService.documentStatusCounts());
    }
}
