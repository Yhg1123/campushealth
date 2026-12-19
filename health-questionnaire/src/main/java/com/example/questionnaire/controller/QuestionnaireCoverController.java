package com.example.questionnaire.controller;

import com.example.questionnaire.common.Result;
import com.example.questionnaire.entity.QuestionnaireCover;
import com.example.questionnaire.service.QuestionnaireCoverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.Map;

/**
 * 问卷封面接口：上传到 MinIO、从 MinIO 读取、删除。
 */
@RestController
@RequestMapping("/api/questionnaires/{id}/cover")
@RequiredArgsConstructor
@Tag(name = "问卷封面", description = "问卷封面图片上传/下载（MinIO）")
public class QuestionnaireCoverController {

    private final QuestionnaireCoverService coverService;

    @PostMapping
    @Operation(summary = "上传问卷封面", description = "multipart 字段名 file，只接受 image/*")
    public Result<Map<String, Object>> upload(@PathVariable Long id,
                                              @RequestParam("file") MultipartFile file) throws Exception {
        QuestionnaireCover cover = coverService.upload(id, file);
        return Result.success(Map.of(
                "questionnaireId", cover.getQuestionnaireId(),
                "objectName", cover.getObjectName(),
                "contentType", cover.getContentType(),
                "fileSize", cover.getFileSize(),
                "url", "/api/questionnaires/" + id + "/cover"
        ));
    }

    @GetMapping
    @Operation(summary = "读取问卷封面")
    public ResponseEntity<Resource> download(@PathVariable Long id) throws Exception {
        QuestionnaireCover cover = coverService.getCover(id);
        InputStream inputStream = coverService.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(cover.getContentType()))
                .contentLength(cover.getFileSize())
                .header(HttpHeaders.CACHE_CONTROL, "max-age=600")
                .body(new InputStreamResource(inputStream));
    }

    @DeleteMapping
    @Operation(summary = "删除问卷封面")
    public Result<Void> delete(@PathVariable Long id) {
        coverService.delete(id);
        return Result.success();
    }
}
