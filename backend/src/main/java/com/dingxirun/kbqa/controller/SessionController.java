package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.dto.SessionCreateRequest;
import com.dingxirun.kbqa.entity.ChatSession;
import com.dingxirun.kbqa.security.UserContext;
import com.dingxirun.kbqa.service.SessionService;
import com.dingxirun.kbqa.vo.MessageVO;
import com.dingxirun.kbqa.vo.SessionVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "问答会话")
@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @Operation(summary = "查询我的会话")
    @GetMapping
    public Result<List<SessionVO>> list() {
        return Result.ok(sessionService.list(UserContext.current()));
    }

    @Operation(summary = "创建会话")
    @PostMapping
    public Result<SessionVO> create(@Valid @RequestBody SessionCreateRequest request) {
        ChatSession session = sessionService.create(request, UserContext.current());
        return Result.ok(new SessionVO(session.getSessionId(), session.getKbId(),
                session.getTitle(), session.getStatus(), session.getLastActive(),
                session.getCreatedAt()));
    }

    @Operation(summary = "查询会话消息")
    @GetMapping("/{sessionId}/messages")
    public Result<List<MessageVO>> messages(@PathVariable Long sessionId) {
        return Result.ok(sessionService.messages(sessionId, UserContext.current()));
    }

    @Operation(summary = "删除会话")
    @DeleteMapping("/{sessionId}")
    public Result<Void> delete(@PathVariable Long sessionId) {
        sessionService.delete(sessionId, UserContext.current());
        return Result.ok();
    }
}
