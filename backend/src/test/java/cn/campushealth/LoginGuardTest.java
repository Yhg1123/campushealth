package cn.campushealth;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LoginGuardTest {
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);

    @Test void scopesBucketsWithoutExposingAccount() {
        var guard = new LoginGuard(redis, true, "test");
        var key = guard.key("127.0.0.1", "User123");
        assertEquals(key, guard.key("127.0.0.1", " user123 "));
        assertNotEquals(key, guard.key("127.0.0.2", "User123"));
        assertNotEquals(key, guard.key("127.0.0.1", "User124"));
        assertTrue(key.matches("campus:test:login:[0-9a-f]{64}"));
    }

    @Test void localWindowBlocksNinthAttemptAndClearsAfterSuccess() {
        var guard = new LoginGuard(redis, false, "test");
        for (int n=0;n<8;n++) guard.reserve("a");
        var ex = assertThrows(LoginGuard.Throttled.class, () -> guard.reserve("a"));
        assertEquals(429, ex.status);
        assertTrue(ex.seconds > 0 && ex.seconds <= 60);
        guard.reserve("b");
        guard.clear("a");
        guard.reserve("a");
        verifyNoInteractions(redis);
    }

    @Test void propagatesRedisWaitingTimeToClient() {
        var guard = new LoginGuard(redis, true, "test");
        when(redis.execute(any(RedisScript.class), eq(List.of("a")), eq("60"), eq("8"))).thenReturn(17L);
        var ex = assertThrows(LoginGuard.Throttled.class, () -> guard.reserve("a"));
        assertEquals("17", new ApiErrors().throttled(ex).getHeaders().getFirst("Retry-After"));
        guard.clear("a");
        verify(redis).delete("a");
    }

    @Test void sharedModeDoesNotBypassFailure() {
        var guard = new LoginGuard(redis, true, "test");
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString()))
                .thenThrow(new RedisConnectionFailureException("offline"));
        assertEquals(503, assertThrows(ApiException.class, () -> guard.reserve("a")).status);
    }
}
