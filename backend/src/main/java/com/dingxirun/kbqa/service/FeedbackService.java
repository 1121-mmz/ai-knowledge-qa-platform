package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.dto.FeedbackRequest;
import com.dingxirun.kbqa.entity.ChatMessage;
import com.dingxirun.kbqa.entity.Feedback;
import com.dingxirun.kbqa.mapper.ChatMessageMapper;
import com.dingxirun.kbqa.mapper.FeedbackMapper;
import com.dingxirun.kbqa.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FeedbackService {

    private final FeedbackMapper feedbackMapper;
    private final ChatMessageMapper messageMapper;
    private final SessionService sessionService;

    public Feedback create(FeedbackRequest request, UserPrincipal principal) {
        ChatMessage message = messageMapper.selectById(request.getMessageId());
        if (message == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        sessionService.requireOwned(message.getSessionId(), principal);
        Long duplicate = feedbackMapper.selectCount(new LambdaQueryWrapper<Feedback>()
                .eq(Feedback::getUserId, principal.userId())
                .eq(Feedback::getMessageId, request.getMessageId()));
        if (duplicate > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "该回答已经提交过反馈");
        }
        Feedback feedback = new Feedback();
        feedback.setUserId(principal.userId());
        feedback.setMessageId(request.getMessageId());
        feedback.setRating(request.getRating());
        feedback.setComment(request.getComment());
        feedbackMapper.insert(feedback);
        return feedback;
    }

    public List<Feedback> listBySession(Long sessionId, UserPrincipal principal) {
        sessionService.requireOwned(sessionId, principal);
        List<Long> messageIds = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                        .select(ChatMessage::getMessageId)
                        .eq(ChatMessage::getSessionId, sessionId))
                .stream()
                .map(ChatMessage::getMessageId)
                .toList();
        if (messageIds.isEmpty()) {
            return List.of();
        }
        return feedbackMapper.selectList(new LambdaQueryWrapper<Feedback>()
                .in(Feedback::getMessageId, messageIds)
                .orderByDesc(Feedback::getCreatedAt));
    }
}
