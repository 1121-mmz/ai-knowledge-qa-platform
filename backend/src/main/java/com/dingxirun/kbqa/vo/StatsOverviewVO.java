package com.dingxirun.kbqa.vo;

public record StatsOverviewVO(
        long userCount,
        long knowledgeBaseCount,
        long documentCount,
        long publishedDocumentCount,
        long pendingReviewCount,
        long sessionCount,
        long messageCount,
        long asksToday,
        long refusalsToday,
        double hitRate,
        double refusalRate
) {
}
