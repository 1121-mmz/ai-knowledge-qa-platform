package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.dto.CategoryRequest;
import com.dingxirun.kbqa.entity.Category;
import com.dingxirun.kbqa.entity.KnowledgeBase;
import com.dingxirun.kbqa.mapper.CategoryMapper;
import com.dingxirun.kbqa.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final KnowledgeBaseService knowledgeBaseService;

    public List<Category> list(Long kbId) {
        knowledgeBaseService.get(kbId);
        return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getKbId, kbId)
                .orderByAsc(Category::getSortOrder)
                .orderByAsc(Category::getCategoryId));
    }

    public Category create(CategoryRequest request, UserPrincipal principal) {
        KnowledgeBase kb = knowledgeBaseService.get(request.getKbId());
        knowledgeBaseService.requireManage(kb, principal);
        Category category = new Category();
        category.setKbId(request.getKbId());
        category.setParentId(request.getParentId());
        category.setCategoryName(request.getCategoryName());
        category.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        categoryMapper.insert(category);
        return category;
    }

    public Category update(Long categoryId, CategoryRequest request, UserPrincipal principal) {
        Category category = requireCategory(categoryId);
        KnowledgeBase kb = knowledgeBaseService.get(category.getKbId());
        knowledgeBaseService.requireManage(kb, principal);
        if (!category.getKbId().equals(request.getKbId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不允许跨知识库移动分类");
        }
        category.setParentId(request.getParentId());
        category.setCategoryName(request.getCategoryName());
        category.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        categoryMapper.updateById(category);
        return category;
    }

    public void delete(Long categoryId, UserPrincipal principal) {
        Category category = requireCategory(categoryId);
        KnowledgeBase kb = knowledgeBaseService.get(category.getKbId());
        knowledgeBaseService.requireManage(kb, principal);
        Long children = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getParentId, categoryId));
        if (children > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "请先处理子分类");
        }
        categoryMapper.deleteById(categoryId);
    }

    private Category requireCategory(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "分类不存在");
        }
        return category;
    }
}
