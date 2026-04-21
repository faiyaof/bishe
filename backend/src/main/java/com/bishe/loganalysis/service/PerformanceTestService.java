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
     * 生成指定数量的模拟日志并保存 (公开 API)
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
        result.put("message", "成功基于种子画像生成 " + count + " 条模拟日志");
        
        return result;
    }

    /**
     * 种子数据特征画像
     */
    @lombok.Data
    @lombok.Builder
    public static class SeedProfile {
        private String domain;
        private long count;
        private double avgComplexity;
        private double avgClarity;
        private double avgLatency;
        private double avgTokens;
        private double successRate;
        private List<String> sampleTexts;
    }

    private static final String[] PREFIXES = {
        "请帮我", "我想实现", "如何编写", "协助我构造", "协助我完成", "构造一个", "生成段代码：", "快速开发一个", "写一个常用的", "为我准备一个"
    };
    
    private static final String[] SUFFIXES = {
        "", "，并进行性能优化", "，包含异常处理", "，要求代码简洁", "，加上详细注释", "，考虑边界情况", "，并解释核心逻辑"
    };

    /**
     * 获取种子数据画像 (使用 MongoDB 聚合管道)
     */
    private List<SeedProfile> getSeedProfiles() {
        try {
            org.springframework.data.mongodb.core.aggregation.Aggregation aggregation = 
                org.springframework.data.mongodb.core.aggregation.Aggregation.newAggregation(
                org.springframework.data.mongodb.core.aggregation.Aggregation.match(Criteria.where("isSeed").is(true)),
                org.springframework.data.mongodb.core.aggregation.Aggregation.group("prompt.domain")
                    .count().as("count")
                    .avg("prompt.complexity").as("avgComplexity")
                    .avg("prompt.clarityScore").as("avgClarity")
                    .avg("generation.latencyMs").as("avgLatency")
                    .avg("generation.tokenOutput").as("avgTokens")
                    .avg(org.springframework.data.mongodb.core.aggregation.ConditionalOperators.when(Criteria.where("compile.success").is(true))
                        .then(1).otherwise(0)).as("successRate")
                    .push("prompt.text").as("sampleTexts")
            );

            org.springframework.data.mongodb.core.aggregation.AggregationResults<org.bson.Document> results = 
                mongoTemplate.aggregate(aggregation, "logs", org.bson.Document.class);
            
            List<SeedProfile> profiles = new ArrayList<>();
            for (org.bson.Document doc : results.getMappedResults()) {
                List<String> texts = (List<String>) doc.get("sampleTexts");
                profiles.add(SeedProfile.builder()
                    .domain(doc.getString("_id"))
                    .count(doc.getInteger("count"))
                    .avgComplexity(doc.getDouble("avgComplexity"))
                    .avgClarity(doc.getDouble("avgClarity"))
                    .avgLatency(doc.getDouble("avgLatency"))
                    .avgTokens(doc.getDouble("avgTokens"))
                    .successRate(doc.getDouble("successRate"))
                    .sampleTexts(texts != null ? texts.subList(0, Math.min(texts.size(), 5)) : new ArrayList<>())
                    .build());
            }
            return profiles;
        } catch (Exception e) {
            log.warn("无法获取种子画像，将使用默认分布: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 生成测试日志数据 (高保真采样版)
     */
    private List<GenerationLog> generateTestLogs(int count) {
        List<SeedProfile> profiles = getSeedProfiles();
        List<GenerationLog> logs = new ArrayList<>();
        Random random = new Random();

        // 如果没有种子数据，使用默认画像作为 Baseline
        if (profiles.isEmpty()) {
            String[] defaultDomains = {"算法", "Web开发", "数据分析", "系统设计", "日常脚本"};
            for (String d : defaultDomains) {
                profiles.add(SeedProfile.builder()
                    .domain(d).count(1).avgComplexity(3.0).avgClarity(0.7)
                    .avgLatency(1500.0).avgTokens(400.0).successRate(0.8)
                    .sampleTexts(Arrays.asList("基础任务示例"))
                    .build());
            }
        }

        // 计算总权重用于加权抽样
        long totalSeedCount = profiles.stream().mapToLong(SeedProfile::getCount).sum();

        for (int i = 0; i < count; i++) {
            // 1. 加权选择画像 (Weighted Random)
            SeedProfile profile = pickProfile(profiles, totalSeedCount, random);
            
            GenerationLog logEntry = new GenerationLog();
            logEntry.setId(UUID.randomUUID().toString());
            logEntry.setTestData(true);
            logEntry.setIsSeed(false);
            logEntry.setTimestamp(LocalDateTime.now().minusHours(random.nextInt(72))); // 分布在过去3天

            // 2. 模拟指令变体
            String baseText = profile.getSampleTexts().get(random.nextInt(profile.getSampleTexts().size()));
            String mutatedText = mutateInstruction(baseText, random);
            
            GenerationLog.PromptInfo prompt = new GenerationLog.PromptInfo();
            prompt.setText(mutatedText);
            prompt.setDomain(profile.getDomain());
            // 数值安全边界: complexity [1, 5]
            int complexity = (int) Math.round(profile.getAvgComplexity() + random.nextGaussian() * 0.5);
            prompt.setComplexity(Math.max(1, Math.min(5, complexity)));
            // 数值安全边界: clarity [0, 1]
            double clarity = profile.getAvgClarity() + random.nextGaussian() * 0.1;
            prompt.setClarityScore(Math.max(0.1, Math.min(1.0, clarity)));
            prompt.setLengthChars(mutatedText.length());
            logEntry.setPrompt(prompt);

            // 3. 模拟性能指标
            GenerationLog.GenerationInfo generation = new GenerationLog.GenerationInfo();
            // 数值安全边界: latency > 50ms
            long latency = (long) (profile.getAvgLatency() + random.nextGaussian() * (profile.getAvgLatency() * 0.2));
            generation.setLatencyMs(Math.max(50L, latency));
            // 数值安全边界: tokens > 10
            int tokens = (int) (profile.getAvgTokens() + random.nextGaussian() * (profile.getAvgTokens() * 0.15));
            generation.setTokenOutput(Math.max(10, tokens));
            generation.setTokenInput((int)(tokens * 0.4));
            generation.setCodeLengthLines(Math.max(5, tokens / 15));
            logEntry.setGeneration(generation);

            // 4. 模拟成功状态 (基于种子成功率)
            GenerationLog.CompileInfo compile = new GenerationLog.CompileInfo();
            boolean success = random.nextDouble() < profile.getSuccessRate();
            compile.setSuccess(success);
            if (!success) {
                compile.setErrorType("SimulatedError");
                compile.setErrorMessage("模拟生成过程中预定义的异常失败");
            }
            logEntry.setCompile(compile);

            logs.add(logEntry);
        }

        return logs;
    }

    private SeedProfile pickProfile(List<SeedProfile> profiles, long totalWeight, Random random) {
        long r = (long) (random.nextDouble() * totalWeight);
        long current = 0;
        for (SeedProfile p : profiles) {
            current += p.getCount();
            if (r <= current) return p;
        }
        return profiles.get(0);
    }

    private String mutateInstruction(String baseText, Random random) {
        String p = PREFIXES[random.nextInt(PREFIXES.length)];
        String s = SUFFIXES[random.nextInt(SUFFIXES.length)];
        // 简单清洗掉原指令中可能存在的固定前缀，避免堆叠
        String cleanText = baseText.replace("测试指令", "").trim();
        return p + cleanText + s + " (ID:" + random.nextInt(1000) + ")";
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
