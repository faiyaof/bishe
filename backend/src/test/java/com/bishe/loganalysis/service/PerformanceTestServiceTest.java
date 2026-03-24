package com.bishe.loganalysis.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestPropertySource(locations = "classpath:application.yml")
class PerformanceTestServiceTest {

    @Test
    void contextLoads() {
        // 验证Spring上下文加载成功
        assertTrue(true);
    }
}
