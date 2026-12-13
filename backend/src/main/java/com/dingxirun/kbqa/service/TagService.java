package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.dto.TagRequest;
import com.dingxirun.kbqa.entity.Tag;
import com.dingxirun.kbqa.mapper.TagMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagMapper tagMapper;

    public List<Tag> list() {
        return tagMapper.selectList(new LambdaQueryWrapper<Tag>().orderByAsc(Tag::getTagName));
    }

    public Tag create(TagRequest request) {
        Tag existing = tagMapper.selectOne(new LambdaQueryWrapper<Tag>()
                .eq(Tag::getTagName, request.getTagName())
                .last("LIMIT 1"));
        if (existing != null) {
            return existing;
        }
        Tag tag = new Tag();
        tag.setTagName(request.getTagName());
        tagMapper.insert(tag);
        return tag;
    }

    public Tag getOrCreate(String tagName) {
        Tag tag = tagMapper.selectOne(new LambdaQueryWrapper<Tag>()
                .eq(Tag::getTagName, tagName)
                .last("LIMIT 1"));
        if (tag != null) {
            return tag;
        }
        TagRequest request = new TagRequest();
        request.setTagName(tagName);
        return create(request);
    }
}
