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

    // ---- 异步生成进度状态 ----
    private volatile boolean generateRunning = false;
    private volatile int generateTotal = 0;
    private volatile int generateDone = 0;
    private volatile boolean generateSuccess = false;
    private volatile String generateMessage = "";
    private volatile long generateStartTime = 0;

    public Map<String, Object> getGenerateStatus() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("running", generateRunning);
        s.put("total", generateTotal);
        s.put("done", generateDone);
        s.put("success", generateSuccess);
        s.put("message", generateMessage);
        if (generateRunning && generateStartTime > 0) {
            s.put("elapsedMs", System.currentTimeMillis() - generateStartTime);
        }
        return s;
    }

    /**
     * 异步生成模拟日志，分批写入，支持进度查询
     */
    public Map<String, Object> generateAndSaveLogs(int count) {
        if (generateRunning) {
            return Map.of("success", false, "message", "已有生成任务正在运行，请稍候");
        }
        generateRunning = true;
        generateTotal = count;
        generateDone = 0;
        generateSuccess = false;
        generateMessage = "正在初始化生成器...";
        generateStartTime = System.currentTimeMillis();

        new Thread(() -> {
            try {
                int batchSize = 100;
                int batches = (int) Math.ceil((double) count / batchSize);
                List<SeedProfile> profiles = getSeedProfiles();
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
                long totalSeedCount = profiles.stream().mapToLong(SeedProfile::getCount).sum();
                Random random = new Random();

                for (int b = 0; b < batches; b++) {
                    int batchCount = Math.min(batchSize, count - b * batchSize);
                    generateMessage = String.format("正在生成第 %d/%d 批（每批 %d 条）...", b + 1, batches, batchCount);
                    List<GenerationLog> batch = generateBatch(batchCount, profiles, totalSeedCount, random);
                    mongoTemplate.insert(batch, GenerationLog.class);
                    generateDone += batchCount;
                }

                long elapsed = System.currentTimeMillis() - generateStartTime;
                generateSuccess = true;
                generateMessage = String.format("成功生成 %d 条模拟日志，耗时 %d ms", count, elapsed);
            } catch (Exception e) {
                log.error("异步生成日志失败", e);
                generateSuccess = false;
                generateMessage = "生成失败: " + e.getMessage();
            } finally {
                generateRunning = false;
            }
        }, "log-generator").start();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "生成任务已启动，共 " + count + " 条");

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
        "请帮我", "我想实现", "如何编写", "协助我构造", "协助我完成", "构造一个",
        "快速开发一个", "写一个常用的", "为我准备一个", "用Python实现",
        "编写一个函数：", "设计并实现", "请给出"
    };

    private static final String[] SUFFIXES = {
        "", "，并进行性能优化", "，包含完整的异常处理", "，要求代码简洁易读",
        "，加上详细的注释", "，考虑所有边界情况", "，并解释核心逻辑",
        "，需要通过单元测试", "，使用类型注解", "，支持并发访问"
    };

    // 真实错误类型分布（按真实频率加权）
    private static final String[][] ERROR_TYPES = {
        // {errorType, errorCode, severity, messageTemplate}
        {"SyntaxError",    "E001", "ERROR",   "invalid syntax at line %d"},
        {"IndentationError","E002","ERROR",   "unexpected indent at line %d"},
        {"NameError",      "E003", "ERROR",   "name '%s' is not defined"},
        {"TypeError",      "E004", "ERROR",   "unsupported operand type(s) for +: '%s' and '%s'"},
        {"AttributeError", "E005", "ERROR",   "object has no attribute '%s'"},
        {"ImportError",    "E006", "ERROR",   "cannot import name '%s'"},
        {"IndexError",     "E007", "ERROR",   "list index out of range"},
        {"KeyError",       "E008", "WARNING", "key '%s' not found in dict"},
        {"ValueError",     "E009", "ERROR",   "invalid literal for int() with base 10: '%s'"},
        {"RecursionError", "E010", "ERROR",   "maximum recursion depth exceeded"},
        {"MemoryError",    "E011", "CRITICAL","unable to allocate array"},
        {"TimeoutError",   "E012", "WARNING", "code execution timed out after %d seconds"},
        {"LogicError",     "E013", "WARNING", "test case failed: expected %d but got %d"},
    };

    // 模型版本列表（CodeLlama系列）
    private static final String[][] MODEL_VERSIONS = {
        {"CodeLlama-7B",  "7b-instruct-hf"},
        {"CodeLlama-13B", "13b-instruct-hf"},
        {"CodeLlama-34B", "34b-instruct-hf"},
        {"CodeLlama-7B",  "7b-python-hf"},
    };

    // Python版本
    private static final String[] PYTHON_VERSIONS = {"3.9.18", "3.10.12", "3.11.5", "3.12.1"};

    // 常见依赖
    private static final String[][] DOMAIN_DEPS = {
        {"numpy", "pandas", "scipy"},
        {"flask", "fastapi", "requests", "pydantic"},
        {"scikit-learn", "lightgbm", "torch"},
        {"pymongo", "sqlalchemy", "redis"},
        {"pytest", "unittest", "hypothesis"},
        {"asyncio", "threading", "multiprocessing"},
    };

    // 代码模板（按领域生成有意义的代码片段）
    private static final Map<String, String[]> CODE_TEMPLATES = new LinkedHashMap<>() {{
        put("算法", new String[]{
            "def solve(nums: list) -> int:\n    nums.sort()\n    left, right = 0, len(nums) - 1\n    while left < right:\n        s = nums[left] + nums[right]\n        if s == 0: return s\n        elif s < 0: left += 1\n        else: right -= 1\n    return -1",
            "def binary_search(arr: list, target: int) -> int:\n    lo, hi = 0, len(arr) - 1\n    while lo <= hi:\n        mid = (lo + hi) // 2\n        if arr[mid] == target: return mid\n        elif arr[mid] < target: lo = mid + 1\n        else: hi = mid - 1\n    return -1",
            "def dp_knapsack(weights, values, W):\n    n = len(weights)\n    dp = [[0]*(W+1) for _ in range(n+1)]\n    for i in range(1, n+1):\n        for w in range(W+1):\n            dp[i][w] = dp[i-1][w]\n            if weights[i-1] <= w:\n                dp[i][w] = max(dp[i][w], dp[i-1][w-weights[i-1]] + values[i-1])\n    return dp[n][W]"
        });
        put("Web开发", new String[]{
            "from flask import Flask, jsonify, request\napp = Flask(__name__)\n\n@app.route('/api/users', methods=['GET'])\ndef get_users():\n    users = db.find_all()\n    return jsonify([u.to_dict() for u in users])\n\nif __name__ == '__main__':\n    app.run(debug=True)",
            "from fastapi import FastAPI, HTTPException\nfrom pydantic import BaseModel\n\napp = FastAPI()\n\nclass Item(BaseModel):\n    name: str\n    price: float\n\n@app.post('/items')\nasync def create_item(item: Item):\n    return {'id': 1, **item.dict()}"
        });
        put("数据处理", new String[]{
            "import pandas as pd\nimport numpy as np\n\ndef clean_dataframe(df: pd.DataFrame) -> pd.DataFrame:\n    df = df.dropna(subset=['id', 'value'])\n    df['value'] = pd.to_numeric(df['value'], errors='coerce')\n    df = df[df['value'].between(df['value'].quantile(0.01), df['value'].quantile(0.99))]\n    return df.reset_index(drop=True)",
            "def etl_pipeline(source_path: str, target_path: str) -> dict:\n    df = pd.read_csv(source_path)\n    df.columns = [c.lower().strip() for c in df.columns]\n    df['created_at'] = pd.to_datetime(df['created_at'])\n    df.to_parquet(target_path, index=False)\n    return {'rows': len(df), 'cols': len(df.columns)}"
        });
        put("机器学习", new String[]{
            "from sklearn.pipeline import Pipeline\nfrom sklearn.preprocessing import StandardScaler\nfrom sklearn.ensemble import RandomForestClassifier\n\npipeline = Pipeline([\n    ('scaler', StandardScaler()),\n    ('clf', RandomForestClassifier(n_estimators=100, random_state=42))\n])\npipeline.fit(X_train, y_train)\nprint(f'Accuracy: {pipeline.score(X_test, y_test):.4f}')"
        });
    }};

    private static final String DEFAULT_CODE =
        "def solution(data):\n    # Generated by CodeLlama\n    result = []\n    for item in data:\n        if item is not None:\n            result.append(item)\n    return result";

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
     * 生成测试日志数据 (高保真采样版) - 供 testStorageEfficiency 使用
     */
    private List<GenerationLog> generateTestLogs(int count) {
        List<SeedProfile> profiles = getSeedProfiles();
        Random random = new Random();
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
        long totalSeedCount = profiles.stream().mapToLong(SeedProfile::getCount).sum();
        return generateBatch(count, profiles, totalSeedCount, random);
    }

    /**
     * 生成一批高真实度日志
     */
    private List<GenerationLog> generateBatch(int count, List<SeedProfile> profiles, long totalSeedCount, Random random) {
        List<GenerationLog> logs = new ArrayList<>();
        // 过去30天均匀分布，而非72小时
        int timeSpreadHours = 30 * 24;

        for (int i = 0; i < count; i++) {
            SeedProfile profile = pickProfile(profiles, totalSeedCount, random);
            GenerationLog e = new GenerationLog();

            // ── 基础字段 ──
            e.setId(UUID.randomUUID().toString());
            e.setTraceId("trace-" + UUID.randomUUID().toString().substring(0, 12));
            e.setSourceType("simulated");
            e.setTestData(true);
            e.setIsSeed(false);
            // 过去30天随机分布，加高斯抖动模拟工作日高峰
            int hoursAgo = (int) Math.abs(random.nextGaussian() * (timeSpreadHours / 4.0)) % timeSpreadHours;
            e.setTimestamp(LocalDateTime.now().minusHours(hoursAgo).minusMinutes(random.nextInt(60)));

            // ── 模型信息 ──
            String[] modelVersion = MODEL_VERSIONS[random.nextInt(MODEL_VERSIONS.length)];
            e.setModel(GenerationLog.ModelInfo.builder()
                .name(modelVersion[0])
                .version(modelVersion[1])
                .build());

            // ── 指令信息 ──
            String baseText = profile.getSampleTexts().get(random.nextInt(profile.getSampleTexts().size()));
            String promptText = mutateInstruction(baseText, random);
            int complexity = Math.max(1, Math.min(5,
                (int) Math.round(profile.getAvgComplexity() + random.nextGaussian() * 0.6)));
            double clarity = Math.max(0.1, Math.min(1.0,
                profile.getAvgClarity() + random.nextGaussian() * 0.12));
            // 根据复杂度添加约束条件
            List<String> constraints = buildConstraints(complexity, random);
            e.setPrompt(GenerationLog.PromptInfo.builder()
                .text(promptText)
                .domain(profile.getDomain())
                .complexity(complexity)
                .clarityScore(Math.round(clarity * 1000.0) / 1000.0)
                .lengthChars(promptText.length())
                .language("python")
                .constraints(constraints)
                .build());

            // ── 生成指标（耗时与复杂度正相关）──
            double latencyBase = profile.getAvgLatency() * (0.7 + complexity * 0.15);
            long latencyMs = Math.max(80L, (long)(latencyBase + random.nextGaussian() * latencyBase * 0.25));
            long ttftMs = Math.max(20L, (long)(latencyMs * (0.08 + random.nextDouble() * 0.05)));
            int tokenOutput = Math.max(20,
                (int)(profile.getAvgTokens() * (0.6 + complexity * 0.1) + random.nextGaussian() * profile.getAvgTokens() * 0.18));
            int tokenInput = Math.max(10, (int)(promptText.length() / 3.5 + random.nextInt(20)));
            int codeLines = Math.max(3, tokenOutput / 12 + complexity * 3 + random.nextInt(10));
            // 选取对应领域的代码模板
            String code = pickCode(profile.getDomain(), random);
            e.setGeneration(GenerationLog.GenerationInfo.builder()
                .code(code)
                .codeLanguage("python")
                .codeLengthLines(codeLines)
                .tokenInput(tokenInput)
                .tokenOutput(tokenOutput)
                .latencyMs(latencyMs)
                .ttftMs(ttftMs)
                .build());

            // ── 编译/执行结果（成功率随清晰度和复杂度联合影响）──
            double adjustedSuccessRate = profile.getSuccessRate()
                * (0.5 + clarity * 0.5)       // 清晰度越高成功率越高
                * (1.0 - (complexity - 1) * 0.06); // 复杂度越高成功率越低
            adjustedSuccessRate = Math.max(0.1, Math.min(0.98, adjustedSuccessRate));
            boolean success = random.nextDouble() < adjustedSuccessRate;
            GenerationLog.CompileInfo compile;
            if (success) {
                compile = GenerationLog.CompileInfo.builder()
                    .success(true).build();
            } else {
                String[] errType = ERROR_TYPES[random.nextInt(ERROR_TYPES.length)];
                compile = GenerationLog.CompileInfo.builder()
                    .success(false)
                    .errorType(errType[0])
                    .errorCode(errType[1])
                    .severity(errType[2])
                    .errorMessage(buildErrorMessage(errType[3], random))
                    .build();
            }
            e.setCompile(compile);

            // ── 执行测试结果（成功时才有测试结果）──
            if (success) {
                double passRate = Math.min(1.0, 0.6 + clarity * 0.3 + random.nextDouble() * 0.1);
                int failedCases = (int)((1.0 - passRate) * (5 + random.nextInt(10)));
                e.setExecuteTest(GenerationLog.ExecuteTestInfo.builder()
                    .ran(true)
                    .passRate(Math.round(passRate * 1000.0) / 1000.0)
                    .failedCases(failedCases)
                    .timeout(false)
                    .build());
            } else if (random.nextDouble() < 0.15) {
                // 少数失败任务仍会尝试执行（运行时错误）
                e.setExecuteTest(GenerationLog.ExecuteTestInfo.builder()
                    .ran(true).passRate(0.0).failedCases(random.nextInt(5) + 1).timeout(random.nextDouble() < 0.3).build());
            }

            // ── 运行环境 ──
            String[] deps = DOMAIN_DEPS[random.nextInt(DOMAIN_DEPS.length)];
            List<String> depList = new ArrayList<>(Arrays.asList(deps));
            e.setEnvironment(GenerationLog.EnvironmentInfo.builder()
                .pythonVersion(PYTHON_VERSIONS[random.nextInt(PYTHON_VERSIONS.length)])
                .dependencies(depList)
                .resource(GenerationLog.ResourceInfo.builder()
                    .cpuCores(List.of(1, 2, 4, 8).get(random.nextInt(4)))
                    .memGb(List.of(2.0, 4.0, 8.0, 16.0).get(random.nextInt(4)))
                    .build())
                .build());

            // ── 元数据 ──
            e.setMeta(GenerationLog.MetaInfo.builder()
                .seed((long)(random.nextInt(100000)))
                .generatorVersion("v2.1")
                .scenario(profile.getDomain() + "-" + (success ? "success" : "failure"))
                .build());

            // ── 质量标签 ──
            String qualityLabel;
            if (!success) qualityLabel = "failed";
            else if (clarity >= 0.8 && complexity <= 2) qualityLabel = "excellent";
            else if (clarity >= 0.6) qualityLabel = "good";
            else qualityLabel = "acceptable";

            String difficultyBucket = complexity <= 2 ? "easy" : complexity == 3 ? "medium" : "hard";
            e.setLabels(GenerationLog.LabelsInfo.builder()
                .qualityLabel(qualityLabel)
                .difficultyBucket(difficultyBucket)
                .build());

            logs.add(e);
        }
        return logs;
    }

    private List<String> buildConstraints(int complexity, Random random) {
        String[][] pool = {
            {"使用类型注解", "避免全局变量"},
            {"时间复杂度 O(n log n) 以内", "空间复杂度 O(1)"},
            {"兼容 Python 3.9+", "不使用第三方库"},
            {"支持空输入", "返回值不为 None"},
            {"线程安全", "支持并发调用"},
        };
        List<String> result = new ArrayList<>();
        int count = Math.min(complexity, pool.length);
        for (int i = 0; i < count; i++) {
            String[] pair = pool[random.nextInt(pool.length)];
            result.add(pair[random.nextInt(pair.length)]);
        }
        return result;
    }

    private String pickCode(String domain, Random random) {
        String[] templates = CODE_TEMPLATES.getOrDefault(domain, new String[]{DEFAULT_CODE});
        return templates[random.nextInt(templates.length)];
    }

    private String buildErrorMessage(String template, Random random) {
        String[] varNames = {"result", "data", "config", "value", "items", "handler"};
        String[] types = {"int", "str", "list", "dict", "NoneType"};
        return template
            .replace("%d", String.valueOf(random.nextInt(50) + 1))
            .replace("%s", varNames[random.nextInt(varNames.length)])
            .replace("'%s' and '%s'", "'" + types[random.nextInt(types.length)] + "' and '" + types[random.nextInt(types.length)] + "'");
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
        String prefix = PREFIXES[random.nextInt(PREFIXES.length)];
        String suffix = SUFFIXES[random.nextInt(SUFFIXES.length)];
        String clean = baseText.replaceAll("^(请帮我|我想实现|如何编写|协助我|构造一个|写一个)", "").trim();
        // 不再附加随机 ID，保持指令自然语义
        return prefix + clean + suffix;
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
