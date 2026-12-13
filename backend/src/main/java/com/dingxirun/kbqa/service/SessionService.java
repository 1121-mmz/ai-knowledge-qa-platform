package com.dingxirun.kbqa.service;

import cn.hutool.core.lang.Snowflake;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.dto.SessionCreateRequest;
import com.dingxirun.kbqa.entity.ChatMessage;
import com.dingxirun.kbqa.entity.ChatSession;
import com.dingxirun.kbqa.entity.Feedback;
import com.dingxirun.kbqa.mapper.ChatMessageMapper;
import com.dingxirun.kbqa.mapper.ChatSessionMapper;
import com.dingxirun.kbqa.mapper.FeedbackMapper;
import com.dingxirun.kbqa.security.UserPrincipal;
import com.dingxirun.kbqa.vo.MessageVO;
import com.dingxirun.kbqa.vo.SessionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final FeedbackMapper feedbackMapper;
    private final KnowledgeBaseService knowledgeBaseService;
    private final OperationLogService operationLogService;
    private final Snowflake snowflake;

    public ChatSession create(SessionCreateRequest request, UserPrincipal principal) {
        knowledgeBaseService.get(request.getKbId());
        ChatSession session = new ChatSession();
        session.setSessionId(snowflake.nextId());
        session.setUserId(principal.userId());
        session.setKbId(request.getKbId());
        session.setTitle(StringUtils.hasText(request.getTitle()) ? request.getTitle() : "新对话");
        session.setStatus(1);
        session.setLastActive(LocalDateTime.now());
        sessionMapper.insert(session);
        operationLogService.record(principal.userId(), "CREATE_SESSION", "session",
                String.valueOf(session.getSessionId()), Map.of("kbId", request.getKbId()));
        return session;
    }

    public List<SessionVO> list(UserPrincipal principal) {
        return sessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
                        .eq(ChatSession::getUserId, principal.userId())
                        .eq(ChatSession::getStatus, 1)
                        .orderByDesc(ChatSession::getLastActive))
                .stream()
                .map(session -> new SessionVO(session.getSessionId(), session.getKbId(),
                        session.getTitle(), session.getStatus(), session.getLastActive(),
                        session.getCreatedAt()))
                .toList();
    }

    public List<MessageVO> messages(Long sessionId, UserPrincipal principal) {
        requireOwned(sessionId, principal);
        return messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByAsc(ChatMessage::getCreatedAt)
                        .orderByAsc(ChatMessage::getMessageId))
                .stream()
                .map(message -> new MessageVO(message.getMessageId(), message.getRole(),
                        message.getContent(), message.getTokenCount(), message.getLatencyMs(),
                        message.getRefDocIds(), message.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void delete(Long sessionId, UserPrincipal principal) {
        ChatSession session = requireOwned(sessionId, principal);
        List<Long> messageIds = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                        .select(ChatMessage::getMessageId)
                        .eq(ChatMessage::getSessionId, sessionId))
                .stream()
                .map(ChatMessage::getMessageId)
                .toList();
        if (!messageIds.isEmpty()) {
            feedbackMapper.delete(new LambdaQueryWrapper<Feedback>()
                    .in(Feedback::getMessageId, messageIds));
        }
        messageMapper.delete(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId));
        sessionMapper.deleteById(sessionId);
        operationLogService.record(principal.userId(), "DELETE_SESSION", "session",
                String.valueOf(sessionId), Map.of(
                        "title", session.getTitle() == null ? "" : session.getTitle(),
                        "messageCount", messageIds.size()
                ));
    }

    public ChatSession requireOwned(Long sessionId, UserPrincipal principal) {
        ChatSession session = sessionMapper.selectById(sessionId);
        if (session == null || session.getStatus() == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "会话不存在");
        }
        if (!session.getUserId().equals(principal.userId()) && !principal.hasRole("ADMIN")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "不能访问其他用户的会话");
        }
        return session;
    }
}
