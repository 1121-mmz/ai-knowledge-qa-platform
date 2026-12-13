package com.dingxirun.kbqa.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.dingxirun.kbqa.common.PageResult;
import com.dingxirun.kbqa.document.ChunkDraft;
import com.dingxirun.kbqa.document.DocumentParser;
import com.dingxirun.kbqa.document.DocumentStateMachine;
import com.dingxirun.kbqa.document.DocumentStatus;
import com.dingxirun.kbqa.document.FileStorageService;
import com.dingxirun.kbqa.document.TextChunker;
import com.dingxirun.kbqa.dto.DocumentQuery;
import com.dingxirun.kbqa.dto.DocumentReviewRequest;
import com.dingxirun.kbqa.entity.Category;
import com.dingxirun.kbqa.entity.Document;
import com.dingxirun.kbqa.entity.DocumentChunk;
import com.dingxirun.kbqa.entity.DocumentTag;
import com.dingxirun.kbqa.entity.KnowledgeBase;
import com.dingxirun.kbqa.entity.Tag;
import com.dingxirun.kbqa.integration.rag.RagClient;
import com.dingxirun.kbqa.integration.rag.RagUploadResponse;
import com.dingxirun.kbqa.mapper.CategoryMapper;
import com.dingxirun.kbqa.mapper.DocumentChunkMapper;
import com.dingxirun.kbqa.mapper.DocumentMapper;
import com.dingxirun.kbqa.mapper.DocumentTagMapper;
import com.dingxirun.kbqa.security.UserPrincipal;
import com.dingxirun.kbqa.vo.ChunkVO;
import com.dingxirun.kbqa.vo.DocumentDetailVO;
import com.dingxirun.kbqa.vo.DocumentVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentMapper documentMapper;
    private final DocumentChunkMapper chunkMapper;
    private final DocumentTagMapper documentTagMapper;
    private final CategoryMapper categoryMapper;
    private final KnowledgeBaseService knowledgeBaseService;
    private final TagService tagService;
    private final FileStorageService fileStorageService;
    private final DocumentParser documentParser;
    private final TextChunker textChunker;
    private final DocumentStateMachine stateMachine;
    private final RagClient ragClient;
    private final OperationLogService operationLogService;
    private final cn.hutool.core.lang.Snowflake snowflake;

    @Transactional
    public Document upload(Long kbId, Long categoryId, String title, List<String> tags,
                           boolean submitReview, MultipartFile file, UserPrincipal principal) {
        KnowledgeBase kb = knowledgeBaseService.get(kbId);
        knowledgeBaseService.requireManage(kb, principal);
        if (categoryId != null) {
            Category category = categoryMapper.selectById(categoryId);
            if (category == null || !category.getKbId().equals(kbId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "分类不属于当前知识库");
            }
        }
        Long docId = snowflake.nextId();
        FileStorageService.StoredFile stored = fileStorageService.save(file, docId);
        try {
            String content = documentParser.extract(stored.path(), stored.suffix()).trim();
            List<ChunkDraft> chunks = textChunker.split(content);
            if (chunks.isEmpty()) {
                throw new BusinessException(ErrorCode.UNPROCESSABLE, "文档未解析到有效文本");
            }
            Document document = new Document();
            document.setDocId(docId);
            document.setKbId(kbId);
            document.setCategoryId(categoryId);
            document.setUploaderId(principal.userId());
            document.setTitle(StringUtils.hasText(title) ? title.trim() : stored.originalName());
            document.setContent(content);
            document.setSourceType(2);
            document.setFileSize(stored.size());
            document.setChunkCount(chunks.size());
            document.setStatus(DocumentStatus.PROCESSING.code());
            document.setDeleted(0);
            documentMapper.insert(document);

            for (ChunkDraft draft : chunks) {
                DocumentChunk chunk = new DocumentChunk();
                chunk.setChunkId(snowflake.nextId());
                chunk.setDocId(docId);
                chunk.setKbId(kbId);
                chunk.setChunkIndex(draft.index());
                chunk.setContent(draft.content());
                chunk.setTokenCount(draft.tokenCount());
                chunk.setVectorId(String.valueOf(chunk.getChunkId()));
                chunkMapper.insert(chunk);
            }
            bindTags(docId, tags);

            DocumentStatus target = submitReview ? DocumentStatus.PENDING_REVIEW : DocumentStatus.DRAFT;
            stateMachine.assertTransition(document.getStatus(), target);
            document.setStatus(target.code());
            documentMapper.updateById(document);

            operationLogService.record(principal.userId(), "UPLOAD_DOC", "document",
                    String.valueOf(docId), Map.of(
                            "title", document.getTitle(),
                            "chunkCount", chunks.size(),
                            "status", target.label()
                    ));
            if (submitReview) {
                operationLogService.record(principal.userId(), "SUBMIT_REVIEW", "document",
                        String.valueOf(docId), Map.of(
                                "from", DocumentStatus.PROCESSING.label(),
                                "to", target.label()
                        ));
            }
            return document;
        } catch (RuntimeException ex) {
            fileStorageService.delete(stored.path());
            throw ex;
        }
    }

    public PageResult<DocumentVO> page(DocumentQuery query, UserPrincipal principal) {
        boolean onlyPublished = !(principal.hasRole("ADMIN") || principal.hasRole("KB_ADMIN"));
        Page<DocumentVO> page = new Page<>(
                Math.max(1, query.getPage()),
                Math.min(Math.max(1, query.getSize()), 100)
        );
        IPage<DocumentVO> result = documentMapper.selectDocumentPage(page, query, onlyPublished);
        result.getRecords().forEach(vo -> vo.setStatusName(DocumentStatus.labelOf(vo.getStatus())));
        return PageResult.from(result);
    }

    public DocumentDetailVO detail(Long docId, UserPrincipal principal) {
        Document document = requireDocument(docId);
        requireReadable(document, principal);
        return new DocumentDetailVO(document.getDocId(), document.getKbId(), document.getTitle(),
                document.getContent(), document.getStatus(), DocumentStatus.labelOf(document.getStatus()),
                document.getChunkCount(), document.getUploaderId(), document.getCreatedAt(),
                document.getUpdatedAt());
    }

    public List<ChunkVO> chunks(Long docId, UserPrincipal principal) {
        Document document = requireDocument(docId);
        requireReadable(document, principal);
        return chunkMapper.selectList(new LambdaQueryWrapper<DocumentChunk>()
                        .eq(DocumentChunk::getDocId, docId)
                        .orderByAsc(DocumentChunk::getChunkIndex))
                .stream()
                .map(chunk -> new ChunkVO(chunk.getChunkId(), chunk.getChunkIndex(),
                        chunk.getContent(), chunk.getTokenCount(), chunk.getVectorId()))
                .toList();
    }

    public Document submitReview(Long docId, UserPrincipal principal) {
        Document document = requireDocument(docId);
        requireUploaderOrManager(document, principal);
        stateMachine.assertTransition(document.getStatus(), DocumentStatus.PENDING_REVIEW);
        return changeStatus(document, DocumentStatus.PENDING_REVIEW, principal,
                "SUBMIT_REVIEW", Map.of("to", DocumentStatus.PENDING_REVIEW.label()));
    }

    public Document review(Long docId, DocumentReviewRequest request, UserPrincipal principal) {
        Document document = requireDocument(docId);
        KnowledgeBase kb = knowledgeBaseService.get(document.getKbId());
        knowledgeBaseService.requireManage(kb, principal);
        if (document.getStatus() != DocumentStatus.PENDING_REVIEW.code()) {
            throw new BusinessException(ErrorCode.ILLEGAL_STATE,
                    "只有“待审核”文档可以执行审核");
        }

        if (Boolean.TRUE.equals(request.getApproved())) {
            Path source = findSourceFile(document);
            RagUploadResponse rag = ragClient.ingest(
                    document.getDocId(), document.getKbId(), document.getTitle(), source);
            document.setChunkCount(rag.chunkCount() == null || rag.chunkCount() == 0
                    ? document.getChunkCount() : rag.chunkCount());
            document.setStatus(DocumentStatus.PUBLISHED.code());
            documentMapper.updateById(document);
            operationLogService.record(principal.userId(), "PUBLISH_DOC", "document",
                    String.valueOf(docId), Map.of(
                            "to", DocumentStatus.PUBLISHED.label(),
                            "remark", request.getRemark() == null ? "" : request.getRemark()
                    ));
            return document;
        }

        return changeStatus(document, DocumentStatus.DRAFT, principal,
                "REJECT_DOC", Map.of(
                        "to", DocumentStatus.DRAFT.label(),
                        "remark", request.getRemark() == null ? "" : request.getRemark()
                ));
    }

    public Document archive(Long docId, UserPrincipal principal) {
        Document document = requireDocument(docId);
        KnowledgeBase kb = knowledgeBaseService.get(document.getKbId());
        knowledgeBaseService.requireManage(kb, principal);
        stateMachine.assertTransition(document.getStatus(), DocumentStatus.ARCHIVED);
        ragClient.deleteByDocumentId(document.getDocId());
        return changeStatus(document, DocumentStatus.ARCHIVED, principal,
                "ARCHIVE_DOC", Map.of("to", DocumentStatus.ARCHIVED.label()));
    }

    public Document retry(Long docId, UserPrincipal principal) {
        Document document = requireDocument(docId);
        requireUploaderOrManager(document, principal);
        stateMachine.assertTransition(document.getStatus(), DocumentStatus.PENDING_REVIEW);
        return changeStatus(document, DocumentStatus.PENDING_REVIEW, principal,
                "RETRY_REVIEW", Map.of("to", DocumentStatus.PENDING_REVIEW.label()));
    }

    public void delete(Long docId, UserPrincipal principal) {
        Document document = requireDocument(docId);
        if (!principal.hasRole("ADMIN")) {
            KnowledgeBase kb = knowledgeBaseService.get(document.getKbId());
            knowledgeBaseService.requireManage(kb, principal);
        }
        if (document.getStatus() == DocumentStatus.PUBLISHED.code()) {
            ragClient.deleteByDocumentId(docId);
        }
        document.setDeleted(1);
        documentMapper.updateById(document);
        operationLogService.record(principal.userId(), "DELETE_DOC", "document",
                String.valueOf(docId), Map.of("title", document.getTitle()));
    }

    public Document requireDocument(Long docId) {
        Document document = documentMapper.selectById(docId);
        if (document == null || document.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "文档不存在");
        }
        return document;
    }

    private void requireReadable(Document document, UserPrincipal principal) {
        if (principal.hasRole("ADMIN") || principal.hasRole("KB_ADMIN")
                || document.getUploaderId().equals(principal.userId())
                || document.getStatus() == DocumentStatus.PUBLISHED.code()) {
            return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "该文档尚未发布");
    }

    private void requireUploaderOrManager(Document document, UserPrincipal principal) {
        if (principal.hasRole("ADMIN") || document.getUploaderId().equals(principal.userId())) {
            return;
        }
        KnowledgeBase kb = knowledgeBaseService.get(document.getKbId());
        knowledgeBaseService.requireManage(kb, principal);
    }

    private Document changeStatus(Document document, DocumentStatus target,
                                  UserPrincipal principal, String operation, Map<String, ?> detail) {
        document.setStatus(target.code());
        documentMapper.updateById(document);
        operationLogService.record(principal.userId(), operation, "document",
                String.valueOf(document.getDocId()), detail);
        return document;
    }

    private void bindTags(Long docId, List<String> tags) {
        if (tags == null) {
            return;
        }
        for (String raw : tags) {
            if (!StringUtils.hasText(raw)) {
                continue;
            }
            String name = raw.trim();
            if (name.length() > 64) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "标签长度不能超过 64 个字符");
            }
            Tag tag = tagService.getOrCreate(name);
            DocumentTag relation = new DocumentTag();
            relation.setDocId(docId);
            relation.setTagId(tag.getTagId());
            documentTagMapper.insert(relation);
        }
    }

    private Path findSourceFile(Document document) {
        for (String suffix : List.of("pdf", "txt", "md")) {
            Path path = fileStorageService.resolve(document.getDocId(), suffix);
            if (java.nio.file.Files.isRegularFile(path)) {
                return path;
            }
        }
        throw new BusinessException(ErrorCode.UNPROCESSABLE, "原始文件不存在，请重新上传文档");
    }
}
