// 【后端测试】【智能候诊】单测核对分段回复的可见文本、转义和不完整字符。
package cn.campushealth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AiReplyStreamTest {
    @Test void exposesOnlyTheFirstPublicReply(){
        assertEquals("给学生的回复",AiReplyStream.preview("{\"reply\":\"给学生的回复\",\"doctorBrief\":\"私有交接\",\"reasoning_content\":\"隐藏内容\"}"));
        assertEquals("",AiReplyStream.preview("{\"doctorBrief\":\"私有交接\",\"reply\":\"回复\"}"));
        assertEquals("",AiReplyStream.preview("analysis {\"reply\":\"不应展示\"}"));
    }
    @Test void handlesEscapedQuotesAndPartialUnicode(){
        assertEquals("你好\n\"说明\"",AiReplyStream.preview("{\"reply\":\"\\u4f60\\u597d\\n\\\"说明\\\"\",\"doctorBrief\":\"不展示\"}"));
        assertEquals("你好",AiReplyStream.preview("{\"reply\":\"你好\\u4f"));
        assertEquals("你好",AiReplyStream.preview("{\"reply\":\"你好\\"));
        assertEquals("",AiReplyStream.preview("{\"reply\":\"\\uD83D"));
        assertEquals("😀",AiReplyStream.preview("{\"reply\":\"\\uD83D\\uDE00"));
    }
}
