package com.example.questionnaire;

import com.example.questionnaire.common.BusinessException;
import com.example.questionnaire.config.MinioConfig;
import com.example.questionnaire.entity.Questionnaire;
import com.example.questionnaire.entity.QuestionnaireCover;
import com.example.questionnaire.mapper.QuestionnaireCoverMapper;
import com.example.questionnaire.mapper.QuestionnaireMapper;
import com.example.questionnaire.service.QuestionnaireCoverService;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 作业二单元测试：封面图片校验、写入 MinIO、数据库记录对象 key。
 */
@ExtendWith(MockitoExtension.class)
class QuestionnaireCoverServiceTest {

    @Mock
    private MinioClient minioClient;
    @Mock
    private QuestionnaireMapper questionnaireMapper;
    @Mock
    private QuestionnaireCoverMapper coverMapper;

    private QuestionnaireCoverService coverService;

    @BeforeEach
    void setUp() {
        MinioConfig config = new MinioConfig();
        config.setBucket("questionnaire-covers");
        coverService = new QuestionnaireCoverService(minioClient, config, questionnaireMapper, coverMapper);
    }

    @Test
    void shouldUploadImageToMinioAndSaveObjectKey() throws Exception {
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setId(3L);
        when(questionnaireMapper.selectById(3L)).thenReturn(questionnaire);
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenReturn(null);
        when(coverMapper.selectById(3L)).thenReturn(null);
        when(coverMapper.insert(any(QuestionnaireCover.class))).thenReturn(1);

        MockMultipartFile file = new MockMultipartFile(
                "file", "cover.png", "image/png", new byte[]{1, 2, 3, 4});

        QuestionnaireCover cover = coverService.upload(3L, file);

        assertTrue(cover.getObjectName().startsWith("questionnaire-3/"));
        assertTrue(cover.getObjectName().endsWith(".png"));
        assertEquals("image/png", cover.getContentType());
        verify(minioClient).putObject(any(PutObjectArgs.class));
        verify(coverMapper).insert(any(QuestionnaireCover.class));
    }

    @Test
    void shouldRejectNonImageFile() throws Exception {
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setId(4L);
        when(questionnaireMapper.selectById(4L)).thenReturn(questionnaire);
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "hello".getBytes());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> coverService.upload(4L, file));

        assertEquals(400, ex.getCode());
        verify(minioClient, never()).putObject(any(PutObjectArgs.class));
    }
}
