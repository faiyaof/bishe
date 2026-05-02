package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.entity.TestRecord;
import com.bishe.loganalysis.repository.TestRecordRepository;
import com.bishe.loganalysis.service.AccuracyValidationService;
import com.bishe.loganalysis.service.DeepSeekService;
import com.bishe.loganalysis.service.PerformanceTestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/test")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TestController {

    private final PerformanceTestService performanceTestService;
    private final AccuracyValidationService accuracyValidationService;
    private final DeepSeekService deepSeekService;
    private final TestRecordRepository testRecordRepository;

    // ==================== 性能测试接口 ====================

    /**
     * 生成模拟日志（异步，立即返回，通过 /generate-status 轮询进度）
     */
    @PostMapping("/generate-logs")
    public ResponseEntity<Map<String, Object>> generateLogs(@RequestBody Map<String, Object> request) {
        int count = request.get("count") != null ?
            Integer.parseInt(request.get("count").toString()) : 100;

        if (count < 1 || count > 10000) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "日志数量必须在1-10000之间"
            ));
        }

        Map<String, Object> result = performanceTestService.generateAndSaveLogs(count);
        return ResponseEntity.ok(result);
    }

    /**
     * 查询模拟日志生成进度
     */
    @GetMapping("/generate-status")
    public ResponseEntity<Map<String, Object>> getGenerateStatus() {
        return ResponseEntity.ok(performanceTestService.getGenerateStatus());
    }

    /**
     * 测试日志存储效率
     */
    @PostMapping("/performance/storage")
    public ResponseEntity<Map<String, Object>> testStorageEfficiency(
            @RequestBody Map<String, Object> request) {
        int batchSize = request.get("batchSize") != null ?
            Integer.parseInt(request.get("batchSize").toString()) : 100;

        Map<String, Object> result = performanceTestService.testStorageEfficiency(batchSize);
        return ResponseEntity.ok(result);
    }

    /**
     * 测试查询响应速度
     */
    @GetMapping("/performance/query")
    public ResponseEntity<Map<String, Object>> testQueryPerformance() {
        Map<String, Object> result = performanceTestService.testQueryPerformance();
        return ResponseEntity.ok(result);
    }

    /**
     * 测试并发性能
     */
    @PostMapping("/performance/concurrent")
    public ResponseEntity<Map<String, Object>> testConcurrentPerformance(
            @RequestBody Map<String, Object> request) {
        int threadCount = request.get("threadCount") != null ?
            Integer.parseInt(request.get("threadCount").toString()) : 10;
        int operationsPerThread = request.get("operationsPerThread") != null ?
            Integer.parseInt(request.get("operationsPerThread").toString()) : 100;

        Map<String, Object> result = performanceTestService.testConcurrentPerformance(threadCount, operationsPerThread);
        return ResponseEntity.ok(result);
    }

    /**
     * 运行完整性能测试套件
     */
    @GetMapping("/performance/full")
    public ResponseEntity<Map<String, Object>> runFullPerformanceTest() {
        Map<String, Object> result = new java.util.LinkedHashMap<>();

        // 存储效率测试
        result.put("storage", performanceTestService.testStorageEfficiency(100));

        // 查询性能测试
        result.put("query", performanceTestService.testQueryPerformance());

        // 并发性能测试
        result.put("concurrent", performanceTestService.testConcurrentPerformance(10, 50));

        result.put("testName", "完整性能测试套件");
        result.put("success", true);

        return ResponseEntity.ok(result);
    }

    // ==================== 准确性验证接口 ====================

    /**
     * 验证预测准确性
     */
    @GetMapping("/accuracy/prediction")
    public ResponseEntity<Map<String, Object>> validatePredictionAccuracy() {
        Map<String, Object> result = accuracyValidationService.validatePredictionAccuracy();
        return ResponseEntity.ok(result);
    }

    /**
     * 验证特征重要性
     */
    @GetMapping("/accuracy/features")
    public ResponseEntity<Map<String, Object>> validateFeatureImportance() {
        Map<String, Object> result = accuracyValidationService.validateFeatureImportance();
        return ResponseEntity.ok(result);
    }

    /**
     * 验证异常检测准确性
     */
    @GetMapping("/accuracy/anomaly")
    public ResponseEntity<Map<String, Object>> validateAnomalyDetection() {
        Map<String, Object> result = accuracyValidationService.validateAnomalyDetection();
        return ResponseEntity.ok(result);
    }

    /**
     * 运行完整准确性验证套件
     */
    @GetMapping("/accuracy/full")
    public ResponseEntity<Map<String, Object>> runFullAccuracyTest() {
        Map<String, Object> result = new java.util.LinkedHashMap<>();

        // 预测准确性验证
        result.put("prediction", accuracyValidationService.validatePredictionAccuracy());

        // 特征重要性验证
        result.put("features", accuracyValidationService.validateFeatureImportance());

        // 异常检测验证
        result.put("anomaly", accuracyValidationService.validateAnomalyDetection());

        result.put("testName", "完整准确性验证套件");
        result.put("success", true);

        return ResponseEntity.ok(result);
    }

    // ==================== DeepSeek AI接口 ====================

    /**
     * 检查DeepSeek API连接状态
     */
    @GetMapping("/ai/status")
    public ResponseEntity<Map<String, Object>> checkAiStatus() {
        Map<String, Object> result = deepSeekService.checkApiStatus();
        return ResponseEntity.ok(result);
    }

    /**
     * 智能分析日志
     */
    @PostMapping("/ai/analyze")
    public ResponseEntity<Map<String, Object>> analyzeLogs(@RequestBody Map<String, Object> request) {
        String logSummary = request.get("logSummary") != null ?
            request.get("logSummary").toString() : "";

        Map<String, Object> result = deepSeekService.analyzeLogs(logSummary);
        return ResponseEntity.ok(result);
    }

    /**
     * 生成优化建议
     */
    @PostMapping("/ai/suggestions")
    public ResponseEntity<Map<String, Object>> generateSuggestions(@RequestBody Map<String, Object> analysisData) {
        Map<String, Object> result = deepSeekService.generateOptimizationSuggestions(analysisData);
        return ResponseEntity.ok(result);
    }

    /**
     * 智能问答
     */
    @PostMapping("/ai/ask")
    public ResponseEntity<Map<String, Object>> askQuestion(@RequestBody Map<String, Object> request) {
        String question = request.get("question") != null ?
            request.get("question").toString() : "";
        String context = request.get("context") != null ?
            request.get("context").toString() : "";

        String answer = deepSeekService.askQuestion(question, context);

        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("success", true);
        result.put("question", question);
        result.put("answer", answer);

        return ResponseEntity.ok(result);
    }

    /**
     * AI预测成功率
     */
    @PostMapping("/ai/predict")
    public ResponseEntity<Map<String, Object>> predictWithAI(@RequestBody Map<String, Object> features) {
        Map<String, Object> result = deepSeekService.predictWithAI(features);
        return ResponseEntity.ok(result);
    }

    /**
     * AI分析异常模式
     */
    @PostMapping("/ai/anomaly-patterns")
    public ResponseEntity<Map<String, Object>> analyzeAnomalyPatterns(@RequestBody Map<String, Object> request) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> anomalies = (List<Map<String, Object>>) request.get("anomalies");

        Map<String, Object> result = deepSeekService.analyzeAnomalyPatterns(anomalies != null ? anomalies : List.of());
        return ResponseEntity.ok(result);
    }

    // ==================== 综合测试接口 ====================

    /**
     * 运行完整系统测试
     */
    @GetMapping("/full-suite")
    public ResponseEntity<Map<String, Object>> runFullTestSuite() {
        Map<String, Object> result = new java.util.LinkedHashMap<>();

        // 1. 性能测试
        log.info("开始性能测试...");
        Map<String, Object> performance = new java.util.LinkedHashMap<>();
        performance.put("storage", performanceTestService.testStorageEfficiency(100));
        performance.put("query", performanceTestService.testQueryPerformance());
        result.put("performance", performance);

        // 2. 准确性验证
        log.info("开始准确性验证...");
        Map<String, Object> accuracy = new java.util.LinkedHashMap<>();
        accuracy.put("prediction", accuracyValidationService.validatePredictionAccuracy());
        accuracy.put("features", accuracyValidationService.validateFeatureImportance());
        accuracy.put("anomaly", accuracyValidationService.validateAnomalyDetection());
        result.put("accuracy", accuracy);

        // 3. AI服务状态
        log.info("检查AI服务状态...");
        result.put("aiStatus", deepSeekService.checkApiStatus());

        result.put("testName", "完整系统测试套件");
        result.put("success", true);
        result.put("timestamp", new java.util.Date());

        return ResponseEntity.ok(result);
    }

    // ==================== 测试记录持久化 ====================

    /** 保存一次测试结果 */
    @PostMapping("/records/save")
    public ResponseEntity<Map<String, Object>> saveTestRecord(@RequestBody Map<String, Object> body) {
        String testName = body.getOrDefault("testName", "未命名测试").toString();
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) body.get("result");
        TestRecord record = TestRecord.builder()
            .id(UUID.randomUUID().toString())
            .testName(testName)
            .createdAt(LocalDateTime.now())
            .result(result)
            .build();
        testRecordRepository.save(record);
        return ResponseEntity.ok(Map.of("success", true, "id", record.getId()));
    }

    /** 查询最近20条测试记录 */
    @GetMapping("/records")
    public ResponseEntity<List<TestRecord>> getTestRecords() {
        return ResponseEntity.ok(testRecordRepository.findTop20ByOrderByCreatedAtDesc());
    }

    /** 删除单条记录 */
    @DeleteMapping("/records/{id}")
    public ResponseEntity<Map<String, Object>> deleteTestRecord(@PathVariable String id) {
        testRecordRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("success", true));
    }
}
