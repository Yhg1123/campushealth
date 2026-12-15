package cn.campushealth;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

/** 问诊消息数据访问接口，对应 consultation_messages 表。 */
@Mapper
public interface ConsultationMessageMapper {
    String COLUMNS = "id, consultation_id AS consultationId, sender_id AS senderId, sender_role AS senderRole, "
            + "content, sent_at AS sentAt, ai_provider AS aiProvider, ai_model AS aiModel";

    @Select("SELECT " + COLUMNS + " FROM consultation_messages WHERE id = #{id}")
    ConsultationMessage findById(long id);

    @Select("SELECT " + COLUMNS + " FROM consultation_messages WHERE consultation_id = #{consultationId} ORDER BY id ASC")
    List<ConsultationMessage> findByConsultationId(String consultationId);

    @Select("SELECT " + COLUMNS + " FROM consultation_messages WHERE consultation_id = #{consultationId} ORDER BY id DESC LIMIT 1")
    ConsultationMessage findLatestByConsultationId(String consultationId);

    @Insert("INSERT INTO consultation_messages (consultation_id, sender_id, sender_role, content, sent_at, ai_provider, ai_model) "
            + "VALUES (#{consultationId}, #{senderId,jdbcType=VARCHAR}, #{senderRole}, #{content}, #{sentAt}, COALESCE(#{aiProvider,jdbcType=VARCHAR}, ''), COALESCE(#{aiModel,jdbcType=VARCHAR}, ''))")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(ConsultationMessage message);
}
