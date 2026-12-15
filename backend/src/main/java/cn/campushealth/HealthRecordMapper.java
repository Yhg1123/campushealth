package cn.campushealth;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 健康档案记录数据访问接口，对应 health_records 表。 */
@Mapper
public interface HealthRecordMapper {
    String COLUMNS = "id, student_id AS studentId, type, title, record_date AS recordDate, source_id AS sourceId, "
            + "operator_name AS operatorName, summary, values_json AS valuesJson";

    @Select("SELECT " + COLUMNS + " FROM health_records WHERE id = #{id}")
    HealthRecord findById(String id);

    @Select("SELECT " + COLUMNS + " FROM health_records WHERE student_id = #{studentId} ORDER BY record_date DESC, id DESC")
    List<HealthRecord> findByStudentId(String studentId);

    @Select("SELECT " + COLUMNS + " FROM health_records WHERE type = #{type} AND source_id = #{sourceId}")
    HealthRecord findBySource(@Param("type") String type, @Param("sourceId") String sourceId);

    @Insert("INSERT INTO health_records (id, student_id, type, title, record_date, source_id, operator_name, summary, values_json) "
            + "VALUES (#{id}, #{studentId}, #{type}, #{title}, #{recordDate}, #{sourceId}, #{operatorName}, #{summary}, #{valuesJson,jdbcType=VARCHAR})")
    int insert(HealthRecord record);
}
