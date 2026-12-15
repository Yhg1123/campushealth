package cn.campushealth;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

import static cn.campushealth.Database.bool;
import static cn.campushealth.Database.map;
import static cn.campushealth.Database.str;

@Repository
public class QuestionnaireQuestions {
    private final Database db;

    public QuestionnaireQuestions(Database db) {
        this.db = db;
    }

    void insert(String questionnaireId, List<Map<String, Object>> questions) {
        int questionOrder = 0;
        for (var question : questions) {
            String questionId = questionnaireId + ":" + str(question, "id");
            Object scoring = question.get("scoring");
            db.insert("questionnaire_questions", map(
                    "id", questionId, "questionnaire_id", questionnaireId, "question_code", question.get("id"),
                    "title", question.get("title"), "kind", question.get("type"), "required", bool(question.get("required")),
                    "scoring_json", scoring == null ? null : db.encode(scoring), "sort_order", questionOrder++));

            int optionOrder = 0;
            for (Object option : (List<?>) question.get("options")) {
                db.insert("questionnaire_options", map(
                        "question_id", questionId, "value", option.toString(), "sort_order", optionOrder++));
            }
        }
    }

    void replace(String questionnaireId, List<Map<String, Object>> questions) {
        db.update("""
                DELETE FROM questionnaire_options WHERE question_id IN
                  (SELECT id FROM questionnaire_questions WHERE questionnaire_id=?)
                """, questionnaireId);
        db.update("DELETE FROM questionnaire_questions WHERE questionnaire_id=?", questionnaireId);
        insert(questionnaireId, questions);
    }
}
