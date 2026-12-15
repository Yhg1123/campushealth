package com.example.questionnaire;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 使用 H2（MySQL 兼容模式）做接口级集成测试，覆盖创建、题目/选项维护、发布和提交。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class QuestionnaireApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String QUESTIONNAIRE_JSON = """
            {
              "title": "健康生活方式问卷",
              "description": "用于演示健康问卷基础接口",
              "questions": [
                {
                  "title": "您平均每天睡眠时长是多少？",
                  "type": "SINGLE",
                  "required": true,
                  "sortOrder": 1,
                  "options": [
                    {"content": "少于6小时"},
                    {"content": "6-8小时"},
                    {"content": "8小时以上"}
                  ]
                },
                {
                  "title": "您平时有哪些运动习惯？",
                  "type": "MULTIPLE",
                  "required": true,
                  "sortOrder": 2,
                  "options": [
                    {"content": "跑步"},
                    {"content": "游泳"},
                    {"content": "基本不运动"}
                  ]
                },
                {
                  "title": "您对健康管理还有什么建议？",
                  "type": "TEXT",
                  "required": false,
                  "sortOrder": 3
                },
                {
                  "title": "请给自己目前的健康状况打分",
                  "type": "RATING",
                  "required": false,
                  "sortOrder": 4
                }
              ]
            }
            """;

    @Test
    void shouldExposeOpenApiDocument() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths['/api/questionnaires'].post").exists())
                .andExpect(jsonPath("$.paths['/api/questionnaires/{questionnaireId}/submissions'].post").exists());
    }

    @Test
    void shouldCreateAndQueryQuestionnaire() throws Exception {
        long id = createQuestionnaire(QUESTIONNAIRE_JSON);

        mockMvc.perform(get("/api/questionnaires/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("健康生活方式问卷"))
                .andExpect(jsonPath("$.data.status").value(0))
                .andExpect(jsonPath("$.data.statusText").value("草稿"))
                .andExpect(jsonPath("$.data.questions.length()").value(4))
                .andExpect(jsonPath("$.data.questions[0].type").value("SINGLE"))
                .andExpect(jsonPath("$.data.questions[0].options.length()").value(3))
                .andExpect(jsonPath("$.data.questions[2].type").value("TEXT"));

        mockMvc.perform(get("/api/questionnaires").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].title").value("健康生活方式问卷"));

        mockMvc.perform(get("/api/questionnaires")
                        .param("keyword", "健康")
                        .param("status", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(put("/api/questionnaires/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"健康生活方式问卷（修订版）\",\"description\":\"已更新描述\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("健康生活方式问卷（修订版）"))
                .andExpect(jsonPath("$.data.description").value("已更新描述"));
    }

    @Test
    void shouldManageQuestionsAndOptionsInDraft() throws Exception {
        long questionnaireId = createQuestionnaire("{\"title\":\"题目和选项管理测试\"}");

        String question = """
                {
                  "title": "您早餐通常吃什么？",
                  "type": "SINGLE",
                  "required": true,
                  "options": [
                    {"content": "燕麦"},
                    {"content": "包子"}
                  ]
                }
                """;
        MvcResult created = mockMvc.perform(post("/api/questionnaires/{id}/questions", questionnaireId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(question))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("您早餐通常吃什么？"))
                .andExpect(jsonPath("$.data.options.length()").value(2))
                .andReturn();
        long questionId = data(created).path("id").asLong();

        String updatedQuestion = """
                {
                  "title": "您早餐通常吃什么？（可多选）",
                  "type": "MULTIPLE",
                  "required": true,
                  "options": [
                    {"content": "燕麦"},
                    {"content": "包子"},
                    {"content": "鸡蛋"}
                  ]
                }
                """;
        mockMvc.perform(put("/api/questionnaires/{qid}/questions/{id}", questionnaireId, questionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatedQuestion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("MULTIPLE"))
                .andExpect(jsonPath("$.data.options.length()").value(3));

        MvcResult addedOption = mockMvc.perform(
                        post("/api/questionnaires/{qid}/questions/{id}/options", questionnaireId, questionId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"content\":\"牛奶\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("牛奶"))
                .andReturn();
        long optionId = data(addedOption).path("id").asLong();

        mockMvc.perform(put("/api/questionnaires/{qid}/questions/{id}/options/{oid}",
                        questionnaireId, questionId, optionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"无糖牛奶\",\"sortOrder\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("无糖牛奶"))
                .andExpect(jsonPath("$.data.sortOrder").value(4));

        mockMvc.perform(delete("/api/questionnaires/{qid}/questions/{id}/options/{oid}",
                        questionnaireId, questionId, optionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/questionnaires/{qid}/questions", questionnaireId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].options.length()").value(3));

        mockMvc.perform(delete("/api/questionnaires/{qid}/questions/{id}", questionnaireId, questionId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/questionnaires/{qid}/questions", questionnaireId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void shouldValidateQuestionAndOptionRules() throws Exception {
        long questionnaireId = createQuestionnaire("{\"title\":\"规则校验测试\"}");

        String duplicateOptions = """
                {
                  "title": "重复选项",
                  "type": "SINGLE",
                  "required": false,
                  "options": [
                    {"content": "是"},
                    {"content": "是"}
                  ]
                }
                """;
        mockMvc.perform(post("/api/questionnaires/{id}/questions", questionnaireId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateOptions))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message", containsString("不能重复")));

        String textWithOptions = """
                {
                  "title": "文本题不应该有选项",
                  "type": "TEXT",
                  "required": false,
                  "options": [
                    {"content": "选项A"},
                    {"content": "选项B"}
                  ]
                }
                """;
        mockMvc.perform(post("/api/questionnaires/{id}/questions", questionnaireId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(textWithOptions))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("只有单选题和多选题")));

        mockMvc.perform(post("/api/questionnaires/{id}/questions", questionnaireId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "开放式问题",
                                  "type": "TEXT",
                                  "required": false
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void shouldEnforceStatusTransitions() throws Exception {
        long emptyId = createQuestionnaire("{\"title\":\"空问卷\"}");
        mockMvc.perform(patch("/api/questionnaires/{id}/status", emptyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("至少需要一道题目")));

        long id = createQuestionnaire(QUESTIONNAIRE_JSON);
        publish(id);

        mockMvc.perform(get("/api/questionnaires/{id}", id))
                .andExpect(jsonPath("$.data.status").value(1))
                .andExpect(jsonPath("$.data.statusText").value("已发布"));

        JsonNode detail = detail(id);
        long questionId = detail.path("questions").get(0).path("id").asLong();
        mockMvc.perform(put("/api/questionnaires/{qid}/questions/{id}", id, questionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "发布后不能修改",
                                  "type": "SINGLE",
                                  "required": true,
                                  "options": [
                                    {"content": "A"},
                                    {"content": "B"}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("草稿")));

        mockMvc.perform(delete("/api/questionnaires/{id}", id))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/questionnaires/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(2))
                .andExpect(jsonPath("$.data.statusText").value("已关闭"));

        mockMvc.perform(patch("/api/questionnaires/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldSubmitAndQueryAnswerRecord() throws Exception {
        long id = createQuestionnaire(QUESTIONNAIRE_JSON);
        JsonNode detail = detail(id);

        mockMvc.perform(post("/api/questionnaires/{id}/submissions", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validSubmission(detail))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("尚未发布")));

        publish(id);

        MvcResult submitted = mockMvc.perform(post("/api/questionnaires/{id}/submissions", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validSubmission(detail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.respondent").value("刘勇志"))
                .andReturn();
        long recordId = data(submitted).path("id").asLong();

        mockMvc.perform(get("/api/submissions/{id}", recordId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.questionnaireId").value(id))
                .andExpect(jsonPath("$.data.answers.length()").value(4))
                .andExpect(jsonPath("$.data.answers[0].type").value("SINGLE"))
                .andExpect(jsonPath("$.data.answers[0].selectedOptions.length()").value(1))
                .andExpect(jsonPath("$.data.answers[1].type").value("MULTIPLE"))
                .andExpect(jsonPath("$.data.answers[1].selectedOptions.length()").value(2))
                .andExpect(jsonPath("$.data.answers[2].textAnswer").value("保证充足睡眠并坚持运动"))
                .andExpect(jsonPath("$.data.answers[3].textAnswer").value("4"));

        mockMvc.perform(get("/api/questionnaires/{id}/submissions", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(recordId));

        JsonNode questions = detail.path("questions");
        JsonNode single = questionByType(questions, "SINGLE");
        JsonNode multiple = questionByType(questions, "MULTIPLE");
        JsonNode text = questionByType(questions, "TEXT");

        List<Map<String, Object>> missingRequired = new ArrayList<>();
        missingRequired.add(answer(text, null, "只回答文本题"));
        Map<String, Object> missingBody = new LinkedHashMap<>();
        missingBody.put("answers", missingRequired);
        mockMvc.perform(post("/api/questionnaires/{id}/submissions", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(missingBody)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("必答题未作答")));

        long wrongOptionId = multiple.path("options").get(0).path("id").asLong();
        Map<String, Object> wrongOptionBody = Map.of("answers", List.of(
                answer(single, List.of(wrongOptionId), null)
        ));
        mockMvc.perform(post("/api/questionnaires/{id}/submissions", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongOptionBody)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("选项不存在或不属于当前题目")));

        long singleOptionId = single.path("options").get(0).path("id").asLong();
        Map<String, Object> duplicateQuestionBody = Map.of("answers", List.of(
                answer(single, List.of(singleOptionId), null),
                answer(single, List.of(singleOptionId), null)
        ));
        mockMvc.perform(post("/api/questionnaires/{id}/submissions", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateQuestionBody)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("不能重复作答")));

        Map<String, Object> duplicateOptionBody = Map.of("answers", List.of(
                answer(multiple, List.of(wrongOptionId, wrongOptionId), null)
        ));
        mockMvc.perform(post("/api/questionnaires/{id}/submissions", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateOptionBody)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("不能重复选择同一选项")));

        mockMvc.perform(patch("/api/questionnaires/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":2}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/questionnaires/{id}/submissions", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validSubmission(detail))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("已关闭")));
    }

    private long createQuestionnaire(String json) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/questionnaires")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        return data(result).asLong();
    }

    private void publish(long id) throws Exception {
        mockMvc.perform(patch("/api/questionnaires/{id}/status", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(1));
    }

    private JsonNode detail(long id) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/questionnaires/{id}", id))
                .andExpect(status().isOk())
                .andReturn();
        return data(result);
    }

    private JsonNode data(MvcResult result) throws Exception {
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(content).path("data");
    }

    private Map<String, Object> validSubmission(JsonNode detail) {
        JsonNode single = questionByType(detail.path("questions"), "SINGLE");
        JsonNode multiple = questionByType(detail.path("questions"), "MULTIPLE");
        JsonNode text = questionByType(detail.path("questions"), "TEXT");
        JsonNode rating = questionByType(detail.path("questions"), "RATING");

        List<Map<String, Object>> answers = new ArrayList<>();
        answers.add(answer(single, List.of(single.path("options").get(1).path("id").asLong()), null));
        answers.add(answer(multiple, List.of(
                multiple.path("options").get(0).path("id").asLong(),
                multiple.path("options").get(1).path("id").asLong()), null));
        answers.add(answer(text, null, "保证充足睡眠并坚持运动"));
        answers.add(answer(rating, null, "4"));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("respondent", "刘勇志");
        body.put("answers", answers);
        return body;
    }

    private Map<String, Object> answer(JsonNode question, List<Long> optionIds, String textAnswer) {
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("questionId", question.path("id").asLong());
        if (optionIds != null) {
            answer.put("optionIds", optionIds);
        }
        if (textAnswer != null) {
            answer.put("textAnswer", textAnswer);
        }
        return answer;
    }

    private JsonNode questionByType(JsonNode questions, String type) {
        for (JsonNode question : questions) {
            if (type.equals(question.path("type").asText())) {
                return question;
            }
        }
        throw new IllegalStateException("测试数据中缺少题型: " + type);
    }
}
