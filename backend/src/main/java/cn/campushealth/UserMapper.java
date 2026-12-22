// 【后端】【账号权限】通过 MyBatis 读取账号数据，为身份校验提供用户信息。
package cn.campushealth;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

// 【后端】功能模块 · 用户认证模块基础开发
@Mapper
public interface UserMapper {
    @Select("SELECT * FROM sys_users WHERE username=#{username}")
    Map<String,Object> findByUsername(String username);
}
