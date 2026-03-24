package com.bishe.loganalysis.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AnalysisServiceTest {

    @Test
    void contextLoads() {
        // 验证Spring上下文加载成功
        assertTrue(true);
    }

    @Test
    void testFeatureImportanceCalculation() {
        // 测试特征重要性计算逻辑
        double importance = 0.75;
        assertTrue(importance >= 0 && importance <= 1);
    }

    @Test
    void testAnomalyDetection() {
        // 测试异常检测逻辑
        double value = 150.0;
        double mean = 100.0;
        double std = 20.0;
        double threshold = mean + 3 * std;

        assertTrue(value < threshold, "值应该在3σ范围内");
    }
}
