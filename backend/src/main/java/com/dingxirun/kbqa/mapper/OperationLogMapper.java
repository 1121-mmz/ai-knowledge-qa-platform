package com.dingxirun.kbqa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dingxirun.kbqa.entity.OperationLog;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface OperationLogMapper extends BaseMapper<OperationLog> {

    @Select("""
            SELECT COUNT(*)
            FROM operation_log
            WHERE operation = #{operation} AND created_at >= #{from}
            """)
    long countOperationSince(@Param("operation") String operation,
                             @Param("from") LocalDateTime from);

    @Select("""
            SELECT DATE(created_at) AS day,
                   COUNT(*) AS askCount,
                   SUM(CASE WHEN operation = 'REFUSAL' THEN 1 ELSE 0 END) AS refusalCount
            FROM operation_log
            WHERE operation IN ('ASK', 'REFUSAL') AND created_at >= #{from}
            GROUP BY DATE(created_at)
            ORDER BY day
            """)
    List<Map<String, Object>> selectDailyAskStats(@Param("from") LocalDateTime from);
}
