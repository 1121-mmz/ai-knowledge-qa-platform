package com.dingxirun.kbqa.controller;

import com.dingxirun.kbqa.common.PageResult;
import com.dingxirun.kbqa.common.Result;
import com.dingxirun.kbqa.document.DocumentStatus;
import com.dingxirun.kbqa.dto.DocumentQuery;
import com.dingxirun.kbqa.dto.DocumentReviewRequest;
import com.dingxirun.kbqa.entity.Document;
import com.dingxirun.kbqa.security.RequireRole;
import com.dingxirun.kbqa.security.UserContext;
import com.dingxirun.kbqa.service.DocumentService;
import com.dingxirun.kbqa.vo.ChunkVO;
import com.dingxirun.kbqa.vo.DocumentDetailVO;
import com.dingxirun.kbqa.vo.DocumentStatusVO;
import com.dingxirun.kbqa.vo.DocumentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Tag(name = "知识文档")
@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @Operation(summary = "多条件分页查询文档")
    @GetMapping
    public Result<PageResult<DocumentVO>> page(@ModelAttribute DocumentQuery query) {
        return Result.ok(documentService.page(query, UserContext.current()));
    }

    @Operation(summary = "上传文档、解析并分块")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<DocumentStatusVO> upload(
            @RequestParam Long kbId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam String title,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(defaultValue = "true") boolean submitReview,
            @RequestPart("file") MultipartFile file) {
        Document document = documentService.upload(kbId, categoryId, title, tags,
                submitReview, file, UserContext.current());
        return Result.ok(toStatusVO(document));
    }

    @Operation(summary = "文档详情")
    @GetMapping("/{docId}")
    public Result<DocumentDetailVO> detail(@PathVariable Long docId) {
        return Result.ok(documentService.detail(docId, UserContext.current()));
    }

    @Operation(summary = "查询文档分块")
    @GetMapping("/{docId}/chunks")
    public Result<List<ChunkVO>> chunks(@PathVariable Long docId) {
        return Result.ok(documentService.chunks(docId, UserContext.current()));
    }

    @Operation(summary = "提交审核")
    @PostMapping("/{docId}/submit-review")
    public Result<DocumentStatusVO> submitReview(@PathVariable Long docId) {
        return Result.ok(toStatusVO(documentService.submitReview(docId, UserContext.current())));
    }

    @Operation(summary = "审核通过或驳回")
    @PostMapping("/{docId}/review")
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<DocumentStatusVO> review(@PathVariable Long docId,
                                           @Valid @RequestBody DocumentReviewRequest request) {
        return Result.ok(toStatusVO(documentService.review(docId, request, UserContext.current())));
    }

    @Operation(summary = "归档已发布文档")
    @PostMapping("/{docId}/archive")
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<DocumentStatusVO> archive(@PathVariable Long docId) {
        return Result.ok(toStatusVO(documentService.archive(docId, UserContext.current())));
    }

    @Operation(summary = "失败文档重新提交")
    @PostMapping("/{docId}/retry")
    public Result<DocumentStatusVO> retry(@PathVariable Long docId) {
        return Result.ok(toStatusVO(documentService.retry(docId, UserContext.current())));
    }

    @Operation(summary = "逻辑删除文档")
    @DeleteMapping("/{docId}")
    @RequireRole({"ADMIN", "KB_ADMIN"})
    public Result<Void> delete(@PathVariable Long docId) {
        documentService.delete(docId, UserContext.current());
        return Result.ok();
    }

    private DocumentStatusVO toStatusVO(Document document) {
        return new DocumentStatusVO(document.getDocId(), document.getStatus(),
                DocumentStatus.labelOf(document.getStatus()), document.getChunkCount());
    }
}
