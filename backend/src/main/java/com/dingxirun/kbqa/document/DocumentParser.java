package com.dingxirun.kbqa.document;

import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class DocumentParser {

    public String extract(Path path, String suffix) {
        try {
            return switch (suffix) {
                case "txt", "md" -> Files.readString(path, StandardCharsets.UTF_8);
                case "pdf" -> extractPdf(path);
                default -> throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "只支持 pdf、txt、md 文件");
            };
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.UNPROCESSABLE, "文档解析失败: " + ex.getMessage());
        }
    }

    private String extractPdf(Path path) throws IOException {
        try (PDDocument document = Loader.loadPDF(path.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        }
    }
}
