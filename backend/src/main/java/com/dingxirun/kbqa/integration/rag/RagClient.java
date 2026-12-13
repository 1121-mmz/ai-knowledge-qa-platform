package com.dingxirun.kbqa.integration.rag;

import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

@Slf4j
@Component
public class RagClient {

    private final RestClient restClient;
    private final String baseUrl;
    private final boolean enabled;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public RagClient(@Value("${app.rag.base-url}") String baseUrl,
                     @Value("${app.rag.enabled}") boolean enabled,
                     ObjectMapper objectMapper) {
        this.baseUrl = baseUrl;
        this.enabled = enabled;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(new JdkClientHttpRequestFactory(httpClient))
                .build();
    }

    public RagUploadResponse ingest(Long docId, Long kbId, String title, Path filePath) {
        if (!enabled) {
            return new RagUploadResponse(200, "RAG disabled; skipped", 0);
        }
        if (!Files.isRegularFile(filePath)) {
            throw new BusinessException(ErrorCode.UNPROCESSABLE, "待发布的原始文件不存在");
        }
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new FileSystemResource(filePath));
        body.add("doc_id", String.valueOf(docId));
        body.add("kb_id", String.valueOf(kbId));
        body.add("title", title);
        try {
            RagUploadResponse response = restClient.post()
                    .uri("/upload")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(RagUploadResponse.class);
            if (response == null || response.code() == null || response.code() != 200) {
                throw new BusinessException(ErrorCode.RAG_UNAVAILABLE,
                        response == null ? "RAG 未返回结果" : response.msg());
            }
            return response;
        } catch (BusinessException ex) {
            throw ex;
        } catch (RestClientException ex) {
            log.warn("RAG ingest failed, docId={}", docId, ex);
            throw new BusinessException(ErrorCode.RAG_UNAVAILABLE, "文档入库 RAG 失败，请稍后重试");
        }
    }

    public RagChatResponse ask(RagChatRequest request) {
        if (!enabled) {
            return RagChatResponse.refusal(0);
        }
        try {
            String json = objectMapper.writeValueAsString(request);
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/ask"))
                    .timeout(Duration.ofSeconds(180))
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> httpResponse = httpClient.send(
                    httpRequest, HttpResponse.BodyHandlers.ofString());
            if (httpResponse.statusCode() != 200) {
                log.warn("RAG chat returned status={}, body={}",
                        httpResponse.statusCode(), httpResponse.body());
                throw new BusinessException(ErrorCode.RAG_UNAVAILABLE, "问答服务返回异常");
            }
            return objectMapper.readValue(httpResponse.body(), RagChatResponse.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "RAG 请求序列化失败");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.RAG_UNAVAILABLE, "问答请求被中断");
        } catch (IOException ex) {
            log.warn("RAG chat I/O failed, sessionId={}", request.sessionId(), ex);
            throw new BusinessException(ErrorCode.RAG_UNAVAILABLE, "问答服务暂时不可用");
        } catch (BusinessException ex) {
            throw ex;
        }
    }

    public void deleteByDocumentId(Long docId) {
        if (!enabled) {
            return;
        }
        try {
            restClient.delete()
                    .uri(uriBuilder -> uriBuilder.path("/doc/delete")
                            .queryParam("doc_id", docId)
                            .build())
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            log.warn("RAG delete failed, docId={}", docId, ex);
        }
    }

    public boolean health() {
        if (!enabled) {
            return true;
        }
        try {
            restClient.get().uri("/health").retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException ex) {
            return false;
        }
    }
}
