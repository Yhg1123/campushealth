package cn.campushealth;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface UserMapper {
    @Select("""
            SELECT id, username, role, name, hospital_id, must_change_password,
                   password_hash, enabled, registration_status
            FROM sys_users WHERE username=#{username}
            """)
    Map<String,Object> findByUsername(String username);

    @Select("SELECT EXISTS (SELECT 1 FROM sys_users WHERE username=#{username})")
    boolean usernameExists(String username);
}
