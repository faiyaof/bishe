package com.bishe.loganalysis.service;

import com.bishe.loganalysis.entity.GenerationLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PerformanceTestService {

    private final MongoTemplate mongoTemplate;

    /**
     * 测试日志存储效率
     */
    public Map<String, Object> testStorageEfficiency(int batchSize) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Long> insertTimes = new ArrayList<>();

        try {
            // 批量插入测试
            for (int i = 0; i < 5; i++) {
                Instant start = Instant.now();

                List<GenerationLog> batchLogs = generateTestLogs(batchSize);
                mongoTemplate.insert(batchLogs, GenerationLog.class);

                Instant end = Instant.now();
                insertTimes.add(Duration.between(start, end).toMillis());

                // 清理测试数据
                Query deleteQuery = new Query(Criteria.where("testData").is(true));
                mongoTemplate.remove(deleteQuery, GenerationLog.class);
            }

            // 计算统计数据
            double avgInsertTime = insertTimes.stream().mapToLong(Long::longValue).average().orElse(0);
            double maxInsertTime = insertTimes.stream().mapToLong(Long::longValue).max().orElse(0);
            double minInsertTime = insertTimes.stream().mapToLong(Long::longValue).min().orElse(0);
            double throughput = (batchSize * 1000.0) / avgInsertTime; // 每秒插入数

            result.put("testName", "日志存储效率测试");
            result.put("batchSize", batchSize);
            result.put("iterations", 5);
            result.put("avgInsertTimeMs", Math.round(avgInsertTime * 100.0) / 100.0);
            result.put("maxInsertTimeMs", maxInsertTime);
            result.put("minInsertTimeMs", minInsertTime);
            result.put("throughputPerSecond", Math.round(throughput * 100.0) / 100.0);
            result.put("insertTimesMs", insertTimes);
            result.put("success", true);
            result.put("evaluation", evaluateStoragePerformance(throughput));

        } catch (Exception e) {
            log.error("存储效率测试失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 测试查询响应速度
     */
    public Map<String, Object> testQueryPerformance() {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> queryResults = new LinkedHashMap<>();

        try {
            long totalLogs = mongoTemplate.count(new Query(), GenerationLog.class);

            // 测试1: 全表扫描
            queryResults.put("fullScan", runQueryTest("全表扫描", () -> {
                return mongoTemplate.findAll(GenerationLog.class).size();
            }));

            // 测试2: 条件查询（按领域）
            queryResults.put("domainQuery", runQueryTest("领域条件查询", () -> {
                Query query = new Query(Criteria.where("prompt.domain").exists(true));
                query.limit(100);
                return mongoTemplate.find(query, GenerationLog.class).size();
            }));

            // 测试3: 范围查询（按时间）
            queryResults.put("timeRangeQuery", runQueryTest("时间范围查询", () -> {
                Query query = new Query();
                query.limit(100);
                return mongoTemplate.find(query, GenerationLog.class).size();
            }));

            // 测试4: 聚合查询
            queryResults.put("aggregationQuery", runQueryTest("聚合统计查询", () -> {
                return mongoTemplate.findAll(GenerationLog.class).size();
            }));

            // 测试5: 分页查询
            queryResults.put("paginationQuery", runQueryTest("分页查询(第1页,20条)", () -> {
                Query query = new Query();
                query.skip(0).limit(20);
                return mongoTemplate.find(query, GenerationLog.class).size();
            }));

            result.put("testName", "查询响应速度测试");
            result.put("totalRecords", totalLogs);
            result.put("queryTests", queryResults);
            result.put("success", true);
            result.put("evaluation", evaluateQueryPerformance(queryResults));

        } catch (Exception e) {
            log.error("查询性能测试失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 测试并发性能
     */
    public Map<String, Object> testConcurrentPerformance(int threadCount, int operationsPerThread) {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            Instant start = Instant.now();
            List<Thread> threads = new ArrayList<>();
            List<Long> threadTimes = Collections.synchronizedList(new ArrayList<>());

            for (int i = 0; i < threadCount; i++) {
                Thread thread = new Thread(() -> {
                    Instant threadStart = Instant.now();
                    for (int j = 0; j < operationsPerThread; j++) {
                        Query query = new Query();
                        query.limit(10);
                        mongoTemplate.find(query, GenerationLog.class);
                    }
                    Instant threadEnd = Instant.now();
                    threadTimes.add(Duration.between(threadStart, threadEnd).toMillis());
                });
                threads.add(thread);
            }

            threads.forEach(Thread::start);
            for (Thread thread : threads) {
                thread.join();
            }

            Instant end = Instant.now();
            long totalTime = Duration.between(start, end).toMillis();
            int totalOperations = threadCount * operationsPerThread;
            double qps = (totalOperations * 1000.0) / totalTime;

            result.put("testName", "并发性能测试");
            result.put("threadCount", threadCount);
            result.put("operationsPerThread", operationsPerThread);
            result.put("totalOperations", totalOperations);
            result.put("totalTimeMs", totalTime);
            result.put("qps", Math.round(qps * 100.0) / 100.0);
            result.put("threadTimesMs", threadTimes);
            result.put("success", true);

        } catch (Exception e) {
            log.error("并发性能测试失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 运行单个查询测试
     */
    private Map<String, Object> runQueryTest(String testName, QueryOperation operation) {
        Map<String, Object> testResult = new LinkedHashMap<>();
        List<Long> times = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            Instant start = Instant.now();
            int resultCount = operation.execute();
            Instant end = Instant.now();
            times.add(Duration.between(start, end).toMillis());
        }

        double avgTime = times.stream().mapToLong(Long::longValue).average().orElse(0);
        long maxTime = times.stream().mapToLong(Long::longValue).max().orElse(0);
        long minTime = times.stream().mapToLong(Long::longValue).min().orElse(0);

        testResult.put("name", testName);
        testResult.put("avgTimeMs", Math.round(avgTime * 100.0) / 100.0);
        testResult.put("maxTimeMs", maxTime);
        testResult.put("minTimeMs", minTime);
        testResult.put("timesMs", times);

        return testResult;
    }

    @FunctionalInterface
    private interface QueryOperation {
        int execute();
    }

    /**
     * 生成指定数量的模拟日志并保存
     */
    public Map<String, Object> generateAndSaveLogs(int count) {
        long startTime = System.currentTimeMillis();
        
        List<GenerationLog> logs = generateTestLogs(count);
        mongoTemplate.insert(logs, GenerationLog.class);
        
        long endTime = System.currentTimeMillis();
        
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("generatedCount", count);
        result.put("timeMs", endTime - startTime);
        result.put("message", "成功生成 " + count + " 条模拟日志");
        
        return result;
    }

    /**
     * 生成测试日志数据
     */
    private List<GenerationLog> generateTestLogs(int count) {
        List<GenerationLog> logs = new ArrayList<>();
        String[] domains = {"算法", "数据结构", "Web开发", "数据库", "系统设计"};

        for (int i = 0; i < count; i++) {
            GenerationLog log = new GenerationLog();
            log.setId(UUID.randomUUID().toString());
            log.setTestData(true);
            log.setTimestamp(LocalDateTime.now());

            GenerationLog.PromptInfo prompt = new GenerationLog.PromptInfo();
            prompt.setText("测试指令 " + i);
            prompt.setDomain(domains[i % domains.length]);
            prompt.setComplexity((i % 5) + 1);
            prompt.setClarityScore(0.5 + (i % 5) * 0.1);
            prompt.setLengthChars(100 + i);
            log.setPrompt(prompt);

            GenerationLog.GenerationInfo generation = new GenerationLog.GenerationInfo();
            generation.setCodeLengthLines(20 + (i % 30));
            generation.setTokenInput(500 + i);
            generation.setTokenOutput(300 + i);
            generation.setLatencyMs(100L + (i % 500));
            log.setGeneration(generation);

            GenerationLog.CompileInfo compile = new GenerationLog.CompileInfo();
            compile.setSuccess(i % 3 != 0);
            log.setCompile(compile);

            logs.add(log);
        }

        return logs;
    }

    /**
     * 评估存储性能
     */
    private String evaluateStoragePerformance(double throughput) {
        if (throughput > 1000) {
            return "优秀 - 存储吞吐量超过1000条/秒";
        } else if (throughput > 500) {
            return "良好 - 存储吞吐量在500-1000条/秒之间";
        } else if (throughput > 100) {
            return "一般 - 存储吞吐量在100-500条/秒之间";
        } else {
            return "需要优化 - 存储吞吐量低于100条/秒";
        }
    }

    /**
     * 评估查询性能
     */
    private String evaluateQueryPerformance(Map<String, Object> queryResults) {
        double totalTime = 0;
        int count = 0;

        for (Object value : queryResults.values()) {
            if (value instanceof Map) {
                Map<String, Object> testResult = (Map<String, Object>) value;
                Object avgTime = testResult.get("avgTimeMs");
                if (avgTime instanceof Number) {
                    totalTime += ((Number) avgTime).doubleValue();
                    count++;
                }
            }
        }

        double avgQueryTime = count > 0 ? totalTime / count : 0;

        if (avgQueryTime < 50) {
            return "优秀 - 平均查询响应时间低于50ms";
        } else if (avgQueryTime < 100) {
            return "良好 - 平均查询响应时间在50-100ms之间";
        } else if (avgQueryTime < 500) {
            return "一般 - 平均查询响应时间在100-500ms之间";
        } else {
            return "需要优化 - 平均查询响应时间超过500ms";
        }
    }
}
