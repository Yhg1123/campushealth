// 【后端】【数据访问】封装 JDBC 查询、写入、字段转换和日期处理，供各业务服务复用。
package cn.campushealth;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class Database {
    final JdbcTemplate jdbc;
    final ObjectMapper json;
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public Database(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc = jdbc; this.json = json; }
    public List<Map<String,Object>> list(String sql, Object... args) { return jdbc.queryForList(sql, args); }
    public Map<String,Object> optional(String sql, Object... args) { var rows=list(sql,args);return rows.isEmpty()?null:rows.getFirst(); }
    public Map<String,Object> one(String sql, Object... args) { var row=optional(sql,args);if(row==null)throw new ApiException(404,"记录不存在。");return row; }
    public int update(String sql, Object... args) { return jdbc.update(sql,args); }
    public int count(String sql,Object...args) { return jdbc.queryForObject(sql,Integer.class,args); }
    public void insert(String table, Map<String,Object> values) {
        // Identifiers are application constants; all values use bound parameters.
        String columns=String.join(",",values.keySet());
        update("INSERT INTO "+table+" ("+columns+") VALUES ("+String.join(",",Collections.nCopies(values.size(),"?"))+")",values.values().toArray());
    }
    public void edit(String table,String id,Map<String,Object> values) {
        var args=new ArrayList<>(values.values());args.add(id);
        update("UPDATE "+table+" SET "+String.join(",",values.keySet().stream().map(k->k+"=?").toList())+" WHERE id=?",args.toArray());
    }
    public String encode(Object value) { try{return json.writeValueAsString(value);}catch(Exception e){throw new ApiException(400,"数据格式不正确。");} }
    public Object decode(Object value) {
        if(value==null)return null;
        try{return json.readValue(value instanceof byte[] bytes?new String(bytes,StandardCharsets.UTF_8):value.toString(),Object.class);}catch(Exception e){throw new IllegalStateException("Invalid stored JSON",e);}
    }
    @SuppressWarnings("unchecked") public Map<String,Object> object(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") public List<Map<String,Object>> objects(Object value){return (List<Map<String,Object>>)value;}
    public static Map<String,Object> map(Object... pairs) { var out=new LinkedHashMap<String,Object>();for(int i=0;i<pairs.length;i+=2)out.put(pairs[i].toString(),pairs[i+1]);return out; }
    public static String str(Map<String,Object> value,String key){var v=value.get(key);return v==null?"":v.toString();}
    public static String text(Map<String,Object> value,String key,int max){String v=str(value,key).trim();ApiException.require(!v.isEmpty()&&v.length()<=max,"请正确填写 "+key+"（最多 "+max+" 字）。");return v;}
    public static boolean bool(Object value){return value instanceof Boolean b?b:value instanceof Number n?n.intValue()!=0:"true".equalsIgnoreCase(String.valueOf(value));}
    public static int integer(Map<String,Object> value,String key,int min,int max){try{double n=Double.parseDouble(str(value,key));ApiException.require(n==Math.floor(n)&&n>=min&&n<=max,key+" 数值不在允许范围。");return(int)n;}catch(NumberFormatException e){throw new ApiException(400,key+" 必须为整数。");}}
    public static String id(String prefix){return prefix+UUID.randomUUID().toString().replace("-","").substring(0,24);}
    public static LocalDate today(){return LocalDate.now(ZONE);}
    public static Timestamp now(){return Timestamp.from(Instant.now());}
    public static String format(Object date){if(date==null)return "";if(date instanceof Timestamp ts)return ts.toLocalDateTime().format(TIME);return date.toString();}
}
