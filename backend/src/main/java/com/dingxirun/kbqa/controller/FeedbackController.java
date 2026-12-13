package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.dto.FeedbackRequest;
import com.dingxirun.kbqa.entity.Feedback;
import com.dingxirun.kbqa.security.UserContext;
import com.dingxirun.kbqa.service.FeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "回答反馈")
@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @Operation(summary = "提交回答反馈")
    @PostMapping
    public Result<Feedback> create(@Valid @RequestBody FeedbackRequest request) {
        return Result.ok(feedbackService.create(request, UserContext.current()));
    }

    @Operation(summary = "查询会话反馈")
    @GetMapping("/session/{sessionId}")
    public Result<List<Feedback>> listBySession(@PathVariable Long sessionId) {
        return Result.ok(feedbackService.listBySession(sessionId, UserContext.current()));
    }
}
