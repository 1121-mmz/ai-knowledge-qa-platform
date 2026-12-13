package com.dingxirun.kbqa.vo;

public record CitationVO(
        Long docId,
        String source,
        String title,
        String snippet
) {
}
