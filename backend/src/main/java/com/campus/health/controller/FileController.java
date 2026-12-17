package com.campus.health.controller;

import com.campus.health.common.Result;
import com.campus.health.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

/**
 * 文件上传（默认写入 MinIO 对象存储）
 */
@RestController
@RequestMapping("/file")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    /**
     * @param folder 业务目录，可选 banner / avatar / report / common
     */
    @PostMapping("/upload")
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file,
                                              @RequestParam(value = "folder", required = false) String folder) {
        String url = folder == null ? fileService.upload(file) : fileService.upload(file, folder);
        Map<String, String> data = new HashMap<>();
        data.put("url", url);
        data.put("storage", fileService.activeStorageType());
        return Result.ok("上传成功", data);
    }
}
