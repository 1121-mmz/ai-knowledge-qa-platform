package com.dingxirun.kbqa.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dingxirun.kbqa.common.PageResult;
import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.dto.ChatAskRequest;
import com.dingxirun.kbqa.entity.OperationLog;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.security.UserContext;
import com.dingxirun.kbqa.service.ChatService;
import com.dingxirun.kbqa.service.OperationLogService;
import com.dingxirun.kbqa.vo.ChatAnswerVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "RAG 问答")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final OperationLogService operationLogService;

    @Operation(summary = "基于已发布文档回答并返回引用")
    @PostMapping("/ask")
    public Result<ChatAnswerVO> ask(@Valid @RequestBody ChatAskRequest request) {
        return Result.ok(chatService.ask(request, UserContext.current()));
    }

    @Operation(summary = "查询待人工处理记录")
    @GetMapping("/manual-transfers")
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<PageResult<OperationLog>> manualTransfers(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        Page<OperationLog> result = operationLogService.pageManualTransfers(page, size);
        return Result.ok(PageResult.from(result));
    }
}
