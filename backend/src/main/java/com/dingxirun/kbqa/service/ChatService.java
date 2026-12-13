package com.dingxirun.kbqa.service;

import cn.hutool.core.lang.Snowflake;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.dto.ChatAskRequest;
import com.dingxirun.kbqa.entity.ChatMessage;
import com.dingxirun.kbqa.entity.ChatSession;
import com.dingxirun.kbqa.integration.rag.RagChatRequest;
import com.dingxirun.kbqa.integration.rag.RagChatResponse;
import com.dingxirun.kbqa.integration.rag.RagCitation;
import com.dingxirun.kbqa.integration.rag.RagClient;
import com.dingxirun.kbqa.integration.rag.RagHistoryMessage;
import com.dingxirun.kbqa.mapper.ChatMessageMapper;
import com.dingxirun.kbqa.mapper.ChatSessionMapper;
import com.dingxirun.kbqa.security.UserPrincipal;
import com.dingxirun.kbqa.vo.ChatAnswerVO;
import com.dingxirun.kbqa.vo.CitationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final SessionService sessionService;
    private final OperationLogService operationLogService;
    private final RagClient ragClient;
    private final Snowflake snowflake;
    private final TransactionTemplate transactionTemplate;

    public ChatAnswerVO ask(ChatAskRequest request, UserPrincipal principal) {
        ChatSession session = sessionService.requireOwned(request.getSessionId(), principal);
        List<ChatMessage> historyRows = messageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, session.getSessionId())
                        .orderByDesc(ChatMessage::getCreatedAt)
                        .last("LIMIT 20"));
        Collections.reverse(historyRows);
        boolean firstQuestion = historyRows.stream().noneMatch(m -> "user".equals(m.getRole()));

        ChatMessage userMessage = new ChatMessage();
        userMessage.setMessageId(snowflake.nextId());
        userMessage.setSessionId(session.getSessionId());
        userMessage.setRole("user");
        userMessage.setContent(request.getQuery().trim());
        userMessage.setTokenCount(Math.max(1, request.getQuery().length() / 2));
        userMessage.setCreatedAt(LocalDateTime.now());

        transactionTemplate.executeWithoutResult(status -> {
            messageMapper.insert(userMessage);
            session.setLastActive(LocalDateTime.now());
            if (firstQuestion || "新对话".equals(session.getTitle())) {
                String title = request.getQuery().replace('\n', ' ').trim();
                session.setTitle(title.substring(0, Math.min(20, title.length())));
            }
            sessionMapper.updateById(session);
            operationLogService.record(principal.userId(), "ASK", "session",
                    String.valueOf(session.getSessionId()), Map.of(
                            "messageId", userMessage.getMessageId(),
                            "query", userMessage.getContent()
                    ));
        });

        List<RagHistoryMessage> history = new ArrayList<>();
        for (ChatMessage row : historyRows) {
            history.add(new RagHistoryMessage(row.getRole(), row.getContent()));
        }
        RagChatResponse rag = ragClient.ask(new RagChatRequest(
                session.getSessionId(), session.getKbId(), request.getQuery(), history));

        ChatMessage assistant = new ChatMessage();
        assistant.setMessageId(snowflake.nextId());
        assistant.setSessionId(session.getSessionId());
        assistant.setRole("assistant");
        assistant.setContent(rag.answer());
        assistant.setTokenCount(Math.max(1, rag.answer().length() / 2));
        assistant.setLatencyMs(rag.latencyMs());
        assistant.setCreatedAt(LocalDateTime.now());
        if (rag.citations() != null && !rag.citations().isEmpty()) {
            LinkedHashSet<String> docIds = new LinkedHashSet<>();
            rag.citations().stream()
                    .map(RagCitation::docId)
                    .filter(java.util.Objects::nonNull)
                    .forEach(id -> docIds.add(String.valueOf(id)));
            assistant.setRefDocIds(String.join(",", docIds));
        }

        Long manualTicketId = transactionTemplate.execute(status -> {
            messageMapper.insert(assistant);
            session.setLastActive(LocalDateTime.now());
            sessionMapper.updateById(session);
            Long ticketId = null;
            if (!rag.grounded()) {
                operationLogService.record(principal.userId(), "REFUSAL", "session",
                        String.valueOf(session.getSessionId()), Map.of(
                                "messageId", assistant.getMessageId(),
                                "reason", "NO_EVIDENCE"
                        ));
                ticketId = operationLogService.record(principal.userId(), "TRANSFER_MANUAL", "session",
                        String.valueOf(session.getSessionId()), Map.of(
                                "messageId", assistant.getMessageId(),
                                "query", request.getQuery()
                        ));
            } else {
                operationLogService.record(principal.userId(), "ANSWERED", "session",
                        String.valueOf(session.getSessionId()), Map.of(
                                "messageId", assistant.getMessageId(),
                                "citationCount", rag.citations() == null ? 0 : rag.citations().size()
                        ));
            }
            return ticketId;
        });

        List<CitationVO> citations = rag.citations() == null ? List.of() : rag.citations().stream()
                .map(c -> new CitationVO(c.docId(), c.source(), c.title(), c.snippet()))
                .toList();
        return new ChatAnswerVO(userMessage.getMessageId(), assistant.getMessageId(),
                rag.answer(), rag.grounded(), citations, manualTicketId, rag.latencyMs());
    }
}
