package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.dto.CategoryRequest;
import com.dingxirun.kbqa.entity.Category;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.security.UserContext;
import com.dingxirun.kbqa.service.CategoryService;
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

@Tag(name = "文档分类")
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "查询知识库分类")
    @GetMapping
    public Result<List<Category>> list(@RequestParam Long kbId) {
        return Result.ok(categoryService.list(kbId));
    }

    @Operation(summary = "创建分类")
    @PostMapping
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<Category> create(@Valid @RequestBody CategoryRequest request) {
        return Result.ok(categoryService.create(request, UserContext.current()));
    }

    @Operation(summary = "更新分类")
    @PutMapping("/{categoryId}")
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<Category> update(@PathVariable Long categoryId,
                                   @Valid @RequestBody CategoryRequest request) {
        return Result.ok(categoryService.update(categoryId, request, UserContext.current()));
    }

    @Operation(summary = "删除分类")
    @DeleteMapping("/{categoryId}")
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<Void> delete(@PathVariable Long categoryId) {
        categoryService.delete(categoryId, UserContext.current());
        return Result.ok();
    }
}
