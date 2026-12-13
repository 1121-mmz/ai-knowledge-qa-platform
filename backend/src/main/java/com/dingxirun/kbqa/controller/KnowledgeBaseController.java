package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.dto.KnowledgeBaseRequest;
import com.dingxirun.kbqa.entity.KnowledgeBase;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.security.UserContext;
import com.dingxirun.kbqa.service.KnowledgeBaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "知识库")
@RestController
@RequestMapping("/api/kbs")
@RequiredArgsConstructor
public class KnowledgeBaseController {

    private final KnowledgeBaseService knowledgeBaseService;

    @Operation(summary = "知识库列表")
    @GetMapping
    public Result<List<KnowledgeBase>> list(
            @RequestParam(defaultValue = "false") boolean includeDisabled) {
        boolean admin = UserContext.current().hasRole("ADMIN");
        return Result.ok(knowledgeBaseService.list(includeDisabled && admin));
    }

    @Operation(summary = "知识库详情")
    @GetMapping("/{kbId}")
    public Result<KnowledgeBase> detail(@PathVariable Long kbId) {
        return Result.ok(knowledgeBaseService.get(kbId));
    }

    @Operation(summary = "创建知识库")
    @PostMapping
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<KnowledgeBase> create(@Valid @RequestBody KnowledgeBaseRequest request) {
        return Result.ok(knowledgeBaseService.create(request, UserContext.current()));
    }

    @Operation(summary = "更新知识库")
    @PutMapping("/{kbId}")
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<KnowledgeBase> update(@PathVariable Long kbId,
                                        @Valid @RequestBody KnowledgeBaseRequest request) {
        return Result.ok(knowledgeBaseService.update(kbId, request, UserContext.current()));
    }

    @Operation(summary = "删除知识库")
    @DeleteMapping("/{kbId}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long kbId) {
        knowledgeBaseService.delete(kbId, UserContext.current());
        return Result.ok();
    }
}
