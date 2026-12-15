package cn.campushealth;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 问诊会话数据访问接口，对应 consultations 表。 */
@Mapper
public interface ConsultationMapper {
    String COLUMNS = "id, student_id AS studentId, doctor_id AS doctorId, subject, description, status, "
            + "created_at AS createdAt, version, ai_enabled AS aiEnabled, is_simulated AS simulated";

    @Select("SELECT " + COLUMNS + " FROM consultations WHERE id = #{id}")
    Consultation findById(String id);

    @Select("SELECT " + COLUMNS + " FROM consultations WHERE student_id = #{studentId} ORDER BY created_at DESC, id DESC")
    List<Consultation> findByStudentId(String studentId);

    @Select("SELECT " + COLUMNS + " FROM consultations WHERE doctor_id = #{doctorId} ORDER BY created_at DESC, id DESC")
    List<Consultation> findByDoctorId(String doctorId);

    @Select("SELECT " + COLUMNS + " FROM consultations WHERE status = #{status} ORDER BY created_at ASC, id ASC")
    List<Consultation> findByStatus(String status);

    @Insert("INSERT INTO consultations (id, student_id, doctor_id, subject, description, status, created_at, version, ai_enabled, is_simulated) "
            + "VALUES (#{id}, #{studentId}, #{doctorId,jdbcType=VARCHAR}, #{subject}, #{description}, #{status}, #{createdAt}, #{version}, #{aiEnabled}, #{simulated})")
    int insert(Consultation consultation);

    /** 医生接诊：仅当问诊仍为待接诊且未被接诊时生效。 */
    @Update("UPDATE consultations SET doctor_id = #{doctorId}, status = '进行中', version = version + 1 "
            + "WHERE id = #{id} AND status = '待接诊' AND doctor_id IS NULL")
    int accept(@Param("id") String id, @Param("doctorId") String doctorId);

    /** 更新问诊状态并递增版本号。 */
    @Update("UPDATE consultations SET status = #{status}, version = version + 1 WHERE id = #{id}")
    int updateStatus(@Param("id") String id, @Param("status") String status);
}
