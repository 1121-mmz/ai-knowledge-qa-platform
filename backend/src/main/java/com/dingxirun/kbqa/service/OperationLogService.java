package com.dingxirun.kbqa.service;

import cn.hutool.core.lang.Snowflake;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dingxirun.kbqa.entity.OperationLog;
import com.dingxirun.kbqa.mapper.OperationLogMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final OperationLogMapper operationLogMapper;
    private final Snowflake snowflake;
    private final ObjectMapper objectMapper;

    public Long record(Long userId, String operation, String targetType,
                       String targetId, Map<String, ?> detail) {
        OperationLog log = new OperationLog();
        log.setLogId(snowflake.nextId());
        log.setUserId(userId);
        log.setOperation(operation);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(toJson(detail));
        log.setCreatedAt(LocalDateTime.now());
        operationLogMapper.insert(log);
        return log.getLogId();
    }

    public Page<OperationLog> page(long page, long size, String operation) {
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<OperationLog>()
                .eq(operation != null && !operation.isBlank(), OperationLog::getOperation, operation)
                .orderByDesc(OperationLog::getCreatedAt);
        return operationLogMapper.selectPage(new Page<>(page, Math.min(size, 100)), wrapper);
    }

    public Page<OperationLog> pageManualTransfers(long page, long size) {
        return page(page, size, "TRANSFER_MANUAL");
    }

    private String toJson(Map<String, ?> detail) {
        if (detail == null || detail.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }
}
