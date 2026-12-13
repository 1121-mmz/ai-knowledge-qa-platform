package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.document.DocumentStatus;
import com.dingxirun.kbqa.entity.ChatMessage;
import com.dingxirun.kbqa.entity.ChatSession;
import com.dingxirun.kbqa.entity.Document;
import com.dingxirun.kbqa.entity.KnowledgeBase;
import com.dingxirun.kbqa.entity.User;
import com.dingxirun.kbqa.mapper.ChatMessageMapper;
import com.dingxirun.kbqa.mapper.ChatSessionMapper;
import com.dingxirun.kbqa.mapper.DocumentMapper;
import com.dingxirun.kbqa.mapper.KnowledgeBaseMapper;
import com.dingxirun.kbqa.mapper.OperationLogMapper;
import com.dingxirun.kbqa.mapper.UserMapper;
import com.dingxirun.kbqa.vo.StatsOverviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final UserMapper userMapper;
    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final DocumentMapper documentMapper;
    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final OperationLogMapper operationLogMapper;

    public StatsOverviewVO overview() {
        long users = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getDeleted, 0));
        long kbs = knowledgeBaseMapper.selectCount(new LambdaQueryWrapper<KnowledgeBase>()
                .eq(KnowledgeBase::getDeleted, 0));
        long docs = documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                .eq(Document::getDeleted, 0));
        long published = documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                .eq(Document::getDeleted, 0)
                .eq(Document::getStatus, DocumentStatus.PUBLISHED.code()));
        long pending = documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                .eq(Document::getDeleted, 0)
                .eq(Document::getStatus, DocumentStatus.PENDING_REVIEW.code()));
        long sessions = sessionMapper.selectCount(new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getStatus, 1));
        long messages = messageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>());
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        long asks = operationLogMapper.countOperationSince("ASK", startOfDay);
        long refusals = operationLogMapper.countOperationSince("REFUSAL", startOfDay);
        double refusalRate = asks == 0 ? 0 : (double) refusals / asks;
        double hitRate = asks == 0 ? 0 : (double) (asks - refusals) / asks;
        return new StatsOverviewVO(users, kbs, docs, published, pending, sessions,
                messages, asks, refusals, round(hitRate), round(refusalRate));
    }

    public List<Map<String, Object>> dailyAsks(int days) {
        int safeDays = Math.min(Math.max(days, 1), 90);
        return operationLogMapper.selectDailyAskStats(LocalDate.now().minusDays(safeDays - 1L).atStartOfDay());
    }

    public Map<String, Long> documentStatusCounts() {
        Map<String, Long> result = new LinkedHashMap<>();
        for (DocumentStatus status : List.of(
                DocumentStatus.DRAFT,
                DocumentStatus.PROCESSING,
                DocumentStatus.PENDING_REVIEW,
                DocumentStatus.PUBLISHED,
                DocumentStatus.FAILED,
                DocumentStatus.ARCHIVED)) {
            result.put(status.label(), documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                    .eq(Document::getDeleted, 0)
                    .eq(Document::getStatus, status.code())));
        }
        return result;
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
