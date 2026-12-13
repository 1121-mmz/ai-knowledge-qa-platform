package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.dto.TagRequest;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.service.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "标签")
@RestController
@RequestMapping("/api/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    @Operation(summary = "标签列表")
    @GetMapping
    public Result<List<com.dingxirun.kbqa.entity.Tag>> list() {
        return Result.ok(tagService.list());
    }

    @Operation(summary = "创建标签")
    @PostMapping
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<com.dingxirun.kbqa.entity.Tag> create(@Valid @RequestBody TagRequest request) {
        return Result.ok(tagService.create(request));
    }
}
