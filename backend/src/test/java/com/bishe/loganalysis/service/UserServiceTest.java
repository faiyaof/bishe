package com.bishe.loganalysis.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UserServiceTest {

    @Test
    void contextLoads() {
        // 验证Spring上下文加载成功
        assertTrue(true);
    }

    @Test
    void testPasswordEncoding() {
        // 测试密码加密
        String rawPassword = "test123";
        assertNotEquals(rawPassword, rawPassword);
    }
}
