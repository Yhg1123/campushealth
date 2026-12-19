package com.example.questionnaire.service;

import com.example.questionnaire.common.BusinessException;
import com.example.questionnaire.config.MinioConfig;
import com.example.questionnaire.entity.Questionnaire;
import com.example.questionnaire.entity.QuestionnaireCover;
import com.example.questionnaire.mapper.QuestionnaireCoverMapper;
import com.example.questionnaire.mapper.QuestionnaireMapper;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 问卷封面：图片写入 MinIO，MySQL 只保存对象 key。
 *
 * <p>对象 key 形如 {@code questionnaire-{问卷id}/{uuid}.{扩展名}}。
 * 同一份问卷重复上传会先删除旧对象，避免 MinIO 里留下无主文件。</p>
 */
@Service
@RequiredArgsConstructor
public class QuestionnaireCoverService {

    private final MinioClient minioClient;
    private final MinioConfig minioConfig;
    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionnaireCoverMapper coverMapper;

    @Transactional
    public QuestionnaireCover upload(Long questionnaireId, MultipartFile file) throws Exception {
        Questionnaire questionnaire = questionnaireMapper.selectById(questionnaireId);
        if (questionnaire == null) {
            throw new BusinessException(404, "问卷不存在：" + questionnaireId);
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "封面文件不能为空");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BusinessException(400, "问卷封面必须是图片");
        }

        ensureBucket();
        String objectName = "questionnaire-" + questionnaireId + "/"
                + UUID.randomUUID().toString().replace("-", "") + extension(file.getOriginalFilename());

        minioClient.putObject(PutObjectArgs.builder()
                .bucket(minioConfig.getBucket())
                .object(objectName)
                .stream(file.getInputStream(), file.getSize(), -1)
                .contentType(contentType)
                .build());

        QuestionnaireCover old = coverMapper.selectById(questionnaireId);
        if (old != null) {
            removeObjectQuietly(old.getObjectName());
        }

        QuestionnaireCover cover = new QuestionnaireCover();
        cover.setQuestionnaireId(questionnaireId);
        cover.setObjectName(objectName);
        cover.setContentType(contentType);
        cover.setFileSize(file.getSize());
        cover.setUploadedAt(LocalDateTime.now());
        if (old == null) {
            coverMapper.insert(cover);
        } else {
            coverMapper.updateById(cover);
        }
        return cover;
    }

    public QuestionnaireCover getCover(Long questionnaireId) {
        QuestionnaireCover cover = coverMapper.selectById(questionnaireId);
        if (cover == null) {
            throw new BusinessException(404, "该问卷还没有封面");
        }
        return cover;
    }

    public InputStream download(Long questionnaireId) throws Exception {
        QuestionnaireCover cover = getCover(questionnaireId);
        return minioClient.getObject(GetObjectArgs.builder()
                .bucket(minioConfig.getBucket())
                .object(cover.getObjectName())
                .build());
    }

    @Transactional
    public void delete(Long questionnaireId) {
        QuestionnaireCover cover = coverMapper.selectById(questionnaireId);
        if (cover == null) {
            return;
        }
        removeObjectQuietly(cover.getObjectName());
        coverMapper.deleteById(questionnaireId);
    }

    private void ensureBucket() throws Exception {
        String bucket = minioConfig.getBucket();
        if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
    }

    private void removeObjectQuietly(String objectName) {
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(minioConfig.getBucket())
                    .object(objectName)
                    .build());
        } catch (Exception ignored) {
            // 旧对象删除失败不阻断新封面上传
        }
    }

    private String extension(String filename) {
        if (filename == null) {
            return ".img";
        }
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot) : ".img";
    }
}
