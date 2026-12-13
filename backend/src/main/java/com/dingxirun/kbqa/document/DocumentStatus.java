package com.dingxirun.kbqa.document;

import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum DocumentStatus {
    DRAFT(0, "草稿"),
    PROCESSING(2, "处理中"),
    PENDING_REVIEW(4, "待审核"),
    PUBLISHED(1, "已发布"),
    ARCHIVED(5, "已归档"),
    FAILED(3, "处理失败");

    private static final Map<Integer, DocumentStatus> BY_CODE = Arrays.stream(values())
            .collect(java.util.stream.Collectors.toUnmodifiableMap(DocumentStatus::code, s -> s));

    private final int code;
    private final String label;

    DocumentStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static DocumentStatus fromCode(Integer code) {
        DocumentStatus status = BY_CODE.get(code);
        if (status == null) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE, "未知文档状态: " + code);
        }
        return status;
    }

    public static String labelOf(Integer code) {
        return fromCode(code).label();
    }

    public boolean canTransitionTo(DocumentStatus target) {
        Set<DocumentStatus> allowed = switch (this) {
            case DRAFT -> EnumSet.of(PROCESSING, PENDING_REVIEW);
            case PROCESSING -> EnumSet.of(PENDING_REVIEW, DRAFT, FAILED);
            case PENDING_REVIEW -> EnumSet.of(PUBLISHED, DRAFT, FAILED);
            case PUBLISHED -> EnumSet.of(ARCHIVED);
            case FAILED -> EnumSet.of(PENDING_REVIEW);
            case ARCHIVED -> EnumSet.noneOf(DocumentStatus.class);
        };
        return allowed.contains(target);
    }
}
