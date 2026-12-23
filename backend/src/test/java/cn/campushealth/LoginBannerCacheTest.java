package cn.campushealth;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// 【后端测试】【Redis】【登录页海报】缓存故障时必须继续走公开列表过滤逻辑。
class LoginBannerCacheTest {
    @Test void disabledUsesPublicQuery() { checkBypass(0); }
    @Test void unreachableRedisUsesPublicQuery() { checkBypass(1); }

    private void checkBypass(int port) {
        var posters = mock(PosterService.class);
        List<Map<String,Object>> data = List.of(Map.of("title", "校园服务"));
        when(posters.loginList(false)).thenReturn(data);
        var cache = new LoginBannerCache(posters, new ObjectMapper(), port, "");
        try {
            var result = cache.read();
            assertEquals("BYPASS", result.status());
            assertEquals(data, result.banners());
            verify(posters).loginList(false);
            verifyNoMoreInteractions(posters);
        } finally {
            cache.close();
        }
    }
}
