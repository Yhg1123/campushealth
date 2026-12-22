// 【后端】【智能候诊】从流式响应中提取可展示的回复，处理分段文本与中断。
package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import static cn.campushealth.Database.*;

/** Only public reply content is forwarded; reasoning and the private handoff are never emitted. */
final class AiReplyStream {
    private static final Pattern REPLY = Pattern.compile("^\\s*\\{\\s*\"reply\"\\s*:\\s*\"");
    private static final ScheduledExecutorService DEADLINES = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon(true).name("ai-stream-deadline").factory());
    static String preview(String json) {
        var match=REPLY.matcher(json);if(!match.find())return "";
        var out=new StringBuilder();
        for(int i=match.end();i<json.length()&&out.length()<2200;i++){
            char c=json.charAt(i);if(c=='"')break;
            if(c=='\\'){
                if(++i>=json.length())break;char escaped=json.charAt(i);
                if(escaped=='u'){if(i+4>=json.length())break;try{c=(char)Integer.parseInt(json.substring(i+1,i+5),16);}catch(NumberFormatException e){break;}i+=4;}
                else {c=switch(escaped){case 'n'->'\n';case 'r'->'\r';case 't'->'\t';case 'b'->'\b';case 'f'->'\f';case '"'->'"';case '\\'->'\\';case '/'->'/';default->0;};if(c==0)break;}
            }else if(c<32)break;
            out.append(c);
        }
        if(!out.isEmpty()&&Character.isHighSurrogate(out.charAt(out.length()-1)))out.setLength(out.length()-1);
        return out.toString();
    }
    static String line(Reader input) throws IOException {
        var value=new StringBuilder();int c;
        while((c=input.read())!=-1){if(c=='\n')return value.toString();if(c!='\r')value.append((char)c);if(value.length()>65536)throw new ApiException(502,"AI 返回的数据过长，请稍后重试。");}
        return value.isEmpty()?null:value.toString();
    }
    static String read(HttpClient http,HttpRequest request,ObjectMapper json,BiConsumer<String,String> progress) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(45);
        var response=http.send(request,HttpResponse.BodyHandlers.ofInputStream());
        try(var body=response.body()){
            if(response.statusCode()!=200)throw new ApiException(502,switch(response.statusCode()){case 401->"DeepSeek 密钥验证失败，请联系管理员。";case 402->"DeepSeek 账户余额不足。";case 429->"DeepSeek 请求限流，请稍后重试。";default->"DeepSeek 暂时不可用（"+response.statusCode()+"）。";});
            progress.accept("generating","");
            var timedOut=new AtomicBoolean();
            var timeout=DEADLINES.schedule(()->{timedOut.set(true);try{body.close();}catch(IOException ignored){}},Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
            try(var input=new BufferedReader(new InputStreamReader(body,StandardCharsets.UTF_8))){
                var answer=new StringBuilder();boolean stopped=false,done=false;String value,lastPreview="";
                while((value=line(input))!=null){
                    if(timedOut.get())throw new HttpTimeoutException("AI stream deadline");
                    if(!value.startsWith("data:"))continue;String data=value.substring(5).trim();if(data.isEmpty())continue;
                    if(data.equals("[DONE]")){done=true;break;}
                    var event=json.readValue(data,Map.class);if(event.containsKey("error"))throw new ApiException(502,"DeepSeek 返回服务错误，请稍后重试。");
                    if(!(event.get("choices") instanceof List<?> choices)||choices.isEmpty())continue;
                    var choice=(Map<?,?>)choices.getFirst();Object reason=choice.get("finish_reason");
                    if("length".equals(reason))throw new ApiException(502,"AI 回复被截断，请稍后重试。");if("stop".equals(reason))stopped=true;
                    if(choice.get("delta") instanceof Map<?,?> delta&&delta.get("content") instanceof String text){
                        answer.append(text);if(answer.length()>16000)throw new ApiException(502,"AI 回复过长，请稍后重试。");
                        String current=preview(answer.toString());if(!current.equals(lastPreview)){progress.accept("generating",current);lastPreview=current;}
                    }
                }
                if(timedOut.get())throw new HttpTimeoutException("AI stream deadline");
                if(!done||!stopped||answer.toString().isBlank())throw new ApiException(502,"AI 回复未完整接收，原消息已保留，请稍后重试。");
                return answer.toString();
            }catch(IOException e){if(timedOut.get())throw new HttpTimeoutException("AI stream deadline");throw e;}finally{timeout.cancel(false);}
        }
    }
}
