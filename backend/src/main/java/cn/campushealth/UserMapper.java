package cn.campushealth;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

// 功能模块 · 用户认证模块基础开发
@Mapper
public interface UserMapper {
    @Select("SELECT * FROM sys_users WHERE username=#{username}")
    Map<String,Object> findByUsername(String username);
}
