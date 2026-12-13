package com.dingxirun.kbqa.vo;

import java.util.List;

public record ChatAnswerVO(
        Long userMessageId,
        Long assistantMessageId,
        String answer,
        boolean grounded,
        List<CitationVO> citations,
        Long manualTicketId,
        int latencyMs
) {
}
