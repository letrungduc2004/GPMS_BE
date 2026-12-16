package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.features.defense.service.DefenseScoreExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Xuất bảng điểm Hội đồng bảo vệ ra Excel (tab "Tổng hợp" → nút "Xuất bảng điểm")
 */
@RestController
@RequiredArgsConstructor
public class DefenseScoreExportController {

    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final DefenseScoreExportService defenseScoreExportService;

    /**
     * File .xlsx theo mẫu "Kết quả đánh giá học phần tốt nghiệp" của Hội đồng
     */
    @GetMapping("/defense-council/{councilPublicId}/defense-score/export")
    public ResponseEntity<byte[]> exportCouncilScoreBoard(@PathVariable UUID councilPublicId) {
        DefenseScoreExportService.ExportFile file = defenseScoreExportService.exportCouncilScoreBoard(councilPublicId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file.content());
    }
}
