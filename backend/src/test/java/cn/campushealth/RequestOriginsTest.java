package cn.campushealth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RequestOriginsTest {
    @Test void sameOriginAliasesAndPorts() {
        assertTrue(RequestOrigins.allowed("http://campushealth.test:5500","http","campushealth.test:5500"));
        assertTrue(RequestOrigins.allowed("http://localhost:5500","http","localhost:5500"));
        assertTrue(RequestOrigins.allowed("https://campus.example","https","campus.example:443"));
        assertTrue(RequestOrigins.allowed("http://LOCALHOST:5173","http","127.0.0.1:8080"));
        assertTrue(RequestOrigins.allowed(null,"http","127.0.0.1:8080"));
    }
    @Test void untrustedAndMalformedOriginsStayBlocked() {
        for(String origin:new String[]{"null","https://untrusted.example","tauri://localhost","http://localhost.evil.test:5173","http://user@localhost:5173","http://localhost:5173/path","http://localhost:5173?token=ignored","http://localhost:5173#fragment","not an origin"})
            assertFalse(RequestOrigins.allowed(origin,"http","127.0.0.1:8080"),origin);
        assertFalse(RequestOrigins.allowed("http://campushealth.test:5500","http","campushealth.test:5501"));
    }
}
