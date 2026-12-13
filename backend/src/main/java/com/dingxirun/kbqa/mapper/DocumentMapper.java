package com.dingxirun.kbqa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dingxirun.kbqa.dto.DocumentQuery;
import com.dingxirun.kbqa.entity.Document;
import com.dingxirun.kbqa.vo.DocumentVO;
import org.apache.ibatis.annotations.Param;

public interface DocumentMapper extends BaseMapper<Document> {

    IPage<DocumentVO> selectDocumentPage(Page<DocumentVO> page,
                                         @Param("q") DocumentQuery query,
                                         @Param("onlyPublished") boolean onlyPublished);
}
