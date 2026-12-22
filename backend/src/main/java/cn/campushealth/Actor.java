// 【后端】【账号权限】表示当前请求的用户、角色和所属机构，业务方法通过 require 限定操作角色。
package cn.campushealth;

import java.util.Map;
import static cn.campushealth.Database.*;

public record Actor(String id, String username, String role, String name, String hospitalId, boolean mustChangePassword) {
    public static Actor from(Map<String,Object> row){return new Actor(str(row,"id"),str(row,"username"),str(row,"role"),str(row,"name"),str(row,"hospital_id"),bool(row.get("must_change_password")));}
    public void require(String... roles){for(String r:roles)if(role.equals(r))return;throw new ApiException(403,"当前账号没有此项操作权限。");}
    public Map<String,Object> view(){return map("id",id,"username",username,"role",role,"name",name,"hospitalId",hospitalId,"mustChangePassword",mustChangePassword);}
}
