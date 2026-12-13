package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.dto.KnowledgeBaseRequest;
import com.dingxirun.kbqa.entity.KnowledgeBase;
import com.dingxirun.kbqa.mapper.KnowledgeBaseMapper;
import com.dingxirun.kbqa.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class KnowledgeBaseService {

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final OperationLogService operationLogService;

    public List<KnowledgeBase> list(boolean includeDisabled) {
        LambdaQueryWrapper<KnowledgeBase> wrapper = new LambdaQueryWrapper<KnowledgeBase>()
                .eq(KnowledgeBase::getDeleted, 0)
                .eq(!includeDisabled, KnowledgeBase::getStatus, 1)
                .orderByDesc(KnowledgeBase::getCreatedAt);
        return knowledgeBaseMapper.selectList(wrapper);
    }

    public KnowledgeBase get(Long kbId) {
        KnowledgeBase kb = knowledgeBaseMapper.selectById(kbId);
        if (kb == null || kb.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "知识库不存在");
        }
        return kb;
    }

    public KnowledgeBase create(KnowledgeBaseRequest request, UserPrincipal principal) {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setKbName(request.getKbName());
        kb.setDescription(request.getDescription());
        kb.setOwnerId(principal.userId());
        kb.setStatus(1);
        kb.setDeleted(0);
        knowledgeBaseMapper.insert(kb);
        operationLogService.record(principal.userId(), "CREATE_KB", "knowledge_base",
                String.valueOf(kb.getKbId()), java.util.Map.of("name", kb.getKbName()));
        return kb;
    }

    public KnowledgeBase update(Long kbId, KnowledgeBaseRequest request, UserPrincipal principal) {
        KnowledgeBase kb = get(kbId);
        requireManage(kb, principal);
        kb.setKbName(request.getKbName());
        kb.setDescription(request.getDescription());
        knowledgeBaseMapper.updateById(kb);
        operationLogService.record(principal.userId(), "UPDATE_KB", "knowledge_base",
                String.valueOf(kbId), java.util.Map.of("name", kb.getKbName()));
        return kb;
    }

    public void delete(Long kbId, UserPrincipal principal) {
        KnowledgeBase kb = get(kbId);
        if (!principal.hasRole("ADMIN")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只有系统管理员可删除知识库");
        }
        kb.setDeleted(1);
        kb.setStatus(0);
        knowledgeBaseMapper.updateById(kb);
        operationLogService.record(principal.userId(), "DELETE_KB", "knowledge_base",
                String.valueOf(kbId), java.util.Map.of("name", kb.getKbName()));
    }

    public void requireManage(KnowledgeBase kb, UserPrincipal principal) {
        if (!principal.hasRole("ADMIN")
                && !(principal.hasRole("KB_ADMIN") && principal.userId().equals(kb.getOwnerId()))) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能维护自己负责的知识库");
        }
    }
}
