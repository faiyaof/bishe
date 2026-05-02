package com.bishe.loganalysis.service;

import com.bishe.loganalysis.dto.LogQueryRequest;
import com.bishe.loganalysis.dto.StatisticsResponse;
import com.bishe.loganalysis.entity.GenerationLog;
import com.bishe.loganalysis.repository.GenerationLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.bson.Document;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class LogService {
    
    private final GenerationLogRepository logRepository;
    private final MongoTemplate mongoTemplate;
    
    // 保存单条日志
    public GenerationLog save(GenerationLog log) {
        return logRepository.save(log);
    }
    
    // 批量保存日志
    public int batchSave(List<GenerationLog> logs) {
        List<GenerationLog> saved = logRepository.saveAll(logs);
        return saved.size();
    }
    
    // 分页查询日志
    public Page<GenerationLog> queryLogs(LogQueryRequest request) {
        Query query = new Query();
        List<Criteria> criteriaList = new ArrayList<>();
        
        // 关键词搜索
        if (request.getKeyword() != null && !request.getKeyword().isEmpty()) {
            criteriaList.add(Criteria.where("prompt.text").regex(request.getKeyword(), "i"));
        }
        
        // 领域筛选
        if (request.getDomain() != null && !request.getDomain().isEmpty()) {
            criteriaList.add(Criteria.where("prompt.domain").is(request.getDomain()));
        }
        
        // 复杂度筛选
        if (request.getComplexity() != null) {
            criteriaList.add(Criteria.where("prompt.complexity").is(request.getComplexity()));
        }
        
        // 错误类型筛选
        if (request.getErrorType() != null && !request.getErrorType().isEmpty()) {
            criteriaList.add(Criteria.where("compile.errorType").is(request.getErrorType()));
        }
        
        // 编译状态筛选
        if (request.getCompileSuccess() != null) {
            criteriaList.add(Criteria.where("compile.success").is(request.getCompileSuccess()));
        }
        
        // 质量标签筛选
        if (request.getQualityLabel() != null && !request.getQualityLabel().isEmpty()) {
            criteriaList.add(Criteria.where("labels.qualityLabel").is(request.getQualityLabel()));
        }
        
        // 数据来源筛选
        if (request.getSourceType() != null && !request.getSourceType().isEmpty()) {
            criteriaList.add(Criteria.where("sourceType").is(request.getSourceType()));
        }
        
        // 时间范围
        if (request.getStartDate() != null || request.getEndDate() != null) {
            Criteria dateCriteria = Criteria.where("timestamp");
            if (request.getStartDate() != null) {
                dateCriteria.gte(request.getStartDate());
            }
            if (request.getEndDate() != null) {
                dateCriteria.lte(request.getEndDate());
            }
            criteriaList.add(dateCriteria);
        }
        
        if (!criteriaList.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteriaList.toArray(new Criteria[0])));
        }
        
        // 排序
        String sortBy = request.getSortBy() != null ? request.getSortBy() : "timestamp";
        Sort sort = "asc".equalsIgnoreCase(request.getSortOrder()) 
            ? Sort.by(sortBy).ascending() 
            : Sort.by(sortBy).descending();
        
        int page = request.getPage() != null ? request.getPage() : 0;
        int size = request.getSize() != null ? request.getSize() : 20;
        
        Pageable pageable = PageRequest.of(page, size, sort);
        
        long total = mongoTemplate.count(query, GenerationLog.class);
        List<GenerationLog> logs = mongoTemplate.find(query.with(pageable), GenerationLog.class);
        
        return new org.springframework.data.domain.PageImpl<>(logs, pageable, total);
    }
    
    // 获取总体统计
    public StatisticsResponse getOverallStatistics() {
        long totalCount = logRepository.count();
        long successCount = logRepository.countByCompileSuccess(true);
        long seedCount = logRepository.countByIsSeed(true); // 种子数据量
        long apiCount = logRepository.countBySourceType("api");
        long simCount = logRepository.countBySourceType("simulated");
        if (simCount == 0 && apiCount == 0) { // 兜底：如果没有sourceType字段的数据，默认视为simulated
            simCount = totalCount - seedCount;
        }
        Double successRate = totalCount > 0 ? (double) successCount / totalCount * 100 : 0.0;
        
        // 使用聚合管道计算平均值
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.group()
                .avg("generation.latencyMs").as("avgLatency")
                .avg("generation.tokenOutput").as("avgTokenOutput")
        );
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        Document avgDoc = results.getUniqueMappedResult();
        Double avgLatency = avgDoc != null ? avgDoc.getDouble("avgLatency") : 0.0;
        Double avgTokenOutput = avgDoc != null ? avgDoc.getDouble("avgTokenOutput") : 0.0;
        
        return StatisticsResponse.builder()
            .totalLogs(totalCount)
            .successCount(successCount)
            .seedCount(seedCount) // 种子字段
            .apiCount(apiCount)
            .simCount(simCount)
            .successRate(Math.round(successRate * 100.0) / 100.0)
            .avgLatency(avgLatency != null ? Math.round(avgLatency * 100.0) / 100.0 : 0.0)
            .avgTokenOutput(avgTokenOutput != null ? Math.round(avgTokenOutput * 100.0) / 100.0 : 0.0)
            .build();
    }
    
    // 按领域统计成功率
    /** 构建时间范围 MatchOperation，start/end 均可为 null */
    private MatchOperation buildDateMatch(LocalDateTime start, LocalDateTime end) {
        Criteria c = Criteria.where("timestamp");
        if (start != null) c = c.gte(start);
        if (end != null) c = c.lte(end);
        return Aggregation.match(c);
    }

    public List<Document> getSuccessRateByDomain(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.group("prompt.domain")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1)
                    .otherwise(0))
                .as("success"),
            Aggregation.project()
                .andExpression("_id").as("domain")
                .andExpression("total").as("total")
                .andExpression("success").as("success")
                .andExpression("round(success * 100.0 / total, 2)").as("successRate"),
            Aggregation.sort(Sort.Direction.DESC, "total")
        );
        return mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
    }
    
    // 按数据来源统计
    public List<Document> getStatsBySourceType(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.group("sourceType")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1).otherwise(0)).as("success")
                .avg("generation.latencyMs").as("avgLatency")
                .avg("generation.tokenOutput").as("avgTokens"),
            Aggregation.project()
                .andExpression("_id").as("sourceType")
                .andExpression("total").as("total")
                .andExpression("success").as("success")
                .andExpression("round(success * 100.0 / total, 2)").as("successRate")
                .andExpression("round(avgLatency, 2)").as("avgLatency")
                .andExpression("round(avgTokens, 2)").as("avgTokens"),
            Aggregation.sort(Sort.Direction.DESC, "total")
        );
        return mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
    }

    public List<Document> getStatsByComplexity(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.group("prompt.complexity")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1).otherwise(0)).as("success")
                .avg("generation.latencyMs").as("avgLatency")
                .avg("generation.tokenOutput").as("avgTokens"),
            Aggregation.project()
                .andExpression("_id").as("complexity")
                .andExpression("total").as("total")
                .andExpression("success").as("success")
                .andExpression("round(success * 100.0 / total, 2)").as("successRate")
                .andExpression("round(avgLatency, 2)").as("avgLatency")
                .andExpression("round(avgTokens, 2)").as("avgTokens"),
            Aggregation.sort(Sort.Direction.ASC, "complexity")
        );
        return mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
    }

    public List<Document> getErrorDistribution(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.match(Criteria.where("compile.success").is(false)),
            Aggregation.group("compile.errorType").count().as("count"),
            Aggregation.project()
                .andExpression("_id").as("errorType")
                .andExpression("count").as("count"),
            Aggregation.sort(Sort.Direction.DESC, "count"),
            Aggregation.limit(10)
        );
        return mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
    }

    public List<Document> getClarityVsSuccess(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.bucket("prompt.clarityScore")
                .withBoundaries(0, 0.2, 0.4, 0.6, 0.8, 1.01)
                .withDefaultBucket("other")
                .andOutputCount().as("total")
                .andOutput(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1).otherwise(0)).sum().as("success"),
            Aggregation.project()
                .andExpression("round(_id * 100)").as("clarityMin")
                .andExpression("round((_id + 0.2) * 100)").as("clarityMax")
                .andExpression("total").as("total")
                .andExpression("success").as("success")
                .andExpression("round(success * 100.0 / total, 2)").as("successRate")
        );
        return mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
    }

    public List<Document> getTokenDistribution(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.bucket("generation.tokenOutput")
                .withBoundaries(0, 1000, 4000, 100000)
                .withDefaultBucket("其他")
                .andOutputCount().as("count"),
            Aggregation.project()
                .andExpression("_id").as("range")
                .andExpression("count").as("count")
        );
        List<Document> mapped = mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
        for (Document doc : mapped) {
            Object range = doc.get("range");
            if (range instanceof Number) {
                int val = ((Number) range).intValue();
                doc.put("name", switch (val) {
                    case 0 -> "轻量级任务 (<1k)";
                    case 1000 -> "中等任务 (1k-4k)";
                    case 4000 -> "工程级任务 (>4k)";
                    default -> "其他";
                });
            } else { doc.put("name", "其他"); }
        }
        return mapped;
    }

    public List<Document> getCodeLengthVsFailure(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.bucket("generation.codeLengthLines")
                .withBoundaries(0, 20, 50, 100, 10000)
                .withDefaultBucket("other")
                .andOutputCount().as("total")
                .andOutput(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(false))
                    .then(1).otherwise(0)).sum().as("failed"),
            Aggregation.project()
                .andExpression("_id").as("range")
                .andExpression("total").as("total")
                .andExpression("failed").as("failed")
                .andExpression("round(failed * 100.0 / total, 2)").as("failureRate")
        );
        List<Document> mapped = mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
        for (Document doc : mapped) {
            Object range = doc.get("range");
            if (range instanceof Number) {
                int val = ((Number) range).intValue();
                doc.put("name", switch (val) {
                    case 0 -> "<20行";
                    case 20 -> "20-50行";
                    case 50 -> "50-100行";
                    case 100 -> ">100行";
                    default -> "其他";
                });
            } else { doc.put("name", "其他"); }
        }
        return mapped;
    }

    public List<Document> getLatencyDistribution(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.bucket("generation.latencyMs")
                .withBoundaries(0, 500, 1000, 2000, 5000, 100000)
                .withDefaultBucket("other")
                .andOutputCount().as("count"),
            Aggregation.project()
                .andExpression("_id").as("range")
                .andExpression("count").as("count")
        );
        List<Document> mapped = mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
        for (Document doc : mapped) {
            Object range = doc.get("range");
            if (range instanceof Number) {
                int val = ((Number) range).intValue();
                doc.put("name", switch (val) {
                    case 0 -> "<500ms";
                    case 500 -> "500-1000ms";
                    case 1000 -> "1-2s";
                    case 2000 -> "2-5s";
                    case 5000 -> ">5s";
                    default -> "其他";
                });
            } else { doc.put("name", "其他"); }
        }
        return mapped;
    }

    public List<Document> getDomainComplexityMatrix(LocalDateTime start, LocalDateTime end) {
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.group("prompt.domain", "prompt.complexity")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1).otherwise(0)).as("success")
                .avg("generation.latencyMs").as("avgLatency"),
            Aggregation.project()
                .andExpression("_id.domain").as("domain")
                .andExpression("_id.complexity").as("complexity")
                .andExpression("total").as("total")
                .andExpression("success").as("success")
                .andExpression("round(success * 100.0 / total, 2)").as("successRate")
                .andExpression("round(avgLatency, 2)").as("avgLatency"),
            Aggregation.sort(Sort.Direction.ASC, "domain").and(Sort.Direction.ASC, "complexity")
        );
        return mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
    }

    public List<Document> getTimeSeries(String interval, LocalDateTime start, LocalDateTime end) {
        String dateFormat = switch (interval) {
            case "hour" -> "%Y-%m-%d %H:00";
            case "month" -> "%Y-%m";
            default -> "%Y-%m-%d";
        };
        Aggregation aggregation = Aggregation.newAggregation(
            buildDateMatch(start, end),
            Aggregation.project()
                .and(DateOperators.DateToString.dateOf("timestamp").toString(dateFormat)).as("date")
                .and("compile.success").as("success")
                .and("generation.latencyMs").as("latency")
                .and("generation.tokenOutput").as("tokens"),
            Aggregation.group("date")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("success").equalToValue(true))
                    .then(1).otherwise(0)).as("success")
                .avg("latency").as("avgLatency")
                .sum("tokens").as("totalTokens"),
            Aggregation.project()
                .andExpression("_id").as("date")
                .andExpression("total").as("total")
                .andExpression("success").as("success")
                .andExpression("round(success * 100.0 / total, 2)").as("successRate")
                .andExpression("round(avgLatency, 2)").as("avgLatency")
                .andExpression("totalTokens").as("totalTokens"),
            Aggregation.sort(Sort.Direction.ASC, "date")
        );
        return mongoTemplate.aggregate(aggregation, "logs", Document.class).getMappedResults();
    }

    // 删除日志
    public long deleteLogs(List<String> ids) {
        Query query = new Query(Criteria.where("id").in(ids));
        return mongoTemplate.remove(query, GenerationLog.class).getDeletedCount();
    }

    // 清空所有日志
    public long deleteAllLogs() {
        long count = logRepository.count();
        logRepository.deleteAll();
        log.info("已清空数据库中所有日志记录，共 {} 条", count);
        
        // 可选：通知分析服务重新初始化（如果需要）
        try {
            String url = "http://localhost:5000/api/analysis/train"; // 触发重新训练或重置
            // 这里我们只是异步告知模型已变化，或者直接删除本地模型文件
            new org.springframework.web.client.RestTemplate().postForObject(url, Map.of("force", true), Map.class);
        } catch (Exception e) {
            log.warn("通知分析服务重置失败 (无数据时可能报错，可忽略): {}", e.getMessage());
        }
        
        return count;
    }

    /**
     * 从 HuggingFace 导入数据集 (转发给 Python 分析服务处理)
     */
    public Map<String, Object> importHfDataset(Map<String, Object> request) {
        try {
            String url = "http://localhost:5000/api/analysis/import-hf";
            return new org.springframework.web.client.RestTemplate().postForObject(url, request, Map.class);
        } catch (Exception e) {
            log.error("调用 Python 导入服务失败", e);
            return Map.of("success", false, "message", "无法连接到分析服务: " + e.getMessage());
        }
    }

    /**
     * 获取导入进度
     */
    public Map<String, Object> getImportStatus() {
        try {
            String url = "http://localhost:5000/api/analysis/import-status";
            return new org.springframework.web.client.RestTemplate().getForObject(url, Map.class);
        } catch (Exception e) {
            return Map.of("running", false, "message", "分析服务未连接");
        }
    }

    /**
     * 处理上传的文件导入
     */
    public Map<String, Object> importFile(org.springframework.web.multipart.MultipartFile file, 
                                        String inputField, String outputField, 
                                        String modelName, boolean clearOld, int limit) {
        try {
            String url = "http://localhost:5000/api/analysis/import-file";
            org.springframework.util.MultiValueMap<String, Object> body = new org.springframework.util.LinkedMultiValueMap<>();
            body.add("file", file.getResource());
            body.add("inputField", inputField);
            body.add("outputField", outputField);
            body.add("modelName", modelName);
            body.add("clearOld", String.valueOf(clearOld));
            body.add("limit", String.valueOf(limit));

            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.MULTIPART_FORM_DATA);

            org.springframework.http.HttpEntity<org.springframework.util.MultiValueMap<String, Object>> entity = 
                new org.springframework.http.HttpEntity<>(body, headers);

            return new org.springframework.web.client.RestTemplate().postForObject(url, entity, Map.class);
        } catch (Exception e) {
            log.error("转发文件上传请求失败", e);
            return Map.of("success", false, "message", "文件导入失败: " + e.getMessage());
        }
    }
    
    // 获取异常日志（使用3σ原则）
    public List<Document> getAnomalyLogs() {
        // 先计算均值和标准差
        Aggregation statsAgg = Aggregation.newAggregation(
            Aggregation.group()
                .avg("generation.latencyMs").as("avgLatency")
                .stdDevPop("generation.latencyMs").as("stdLatency")
                .avg("generation.tokenOutput").as("avgTokens")
                .stdDevPop("generation.tokenOutput").as("stdTokens")
        );
        
        AggregationResults<Document> statsResults = mongoTemplate.aggregate(
            statsAgg, "logs", Document.class
        );
        
        Document stats = statsResults.getUniqueMappedResult();
        if (stats == null) return new ArrayList<>();
        
        double avgLatency = stats.getDouble("avgLatency");
        double stdLatency = stats.getDouble("stdLatency");
        double upperBound = avgLatency + 3 * stdLatency;
        
        // 查找超过3σ的异常值
        Query query = new Query(Criteria.where("generation.latencyMs").gt(upperBound));
        query.limit(100);
        
        List<GenerationLog> anomalyLogs = mongoTemplate.find(query, GenerationLog.class);
        
        List<Document> result = new ArrayList<>();
        for (GenerationLog log : anomalyLogs) {
            Document doc = new Document();
            doc.put("id", log.getId());
            doc.put("timestamp", log.getTimestamp());
            doc.put("prompt", log.getPrompt().getText());
            doc.put("latencyMs", log.getGeneration().getLatencyMs());
            doc.put("threshold", upperBound);
            result.add(doc);
        }
        
        return result;
    }
    
    // 获取系统监控指标
    public Document getSystemMetrics() {
        Document metrics = new Document();
        
        // 存储占用
        Document storageStats = mongoTemplate.executeCommand("{ dbStats: 1 }");
        metrics.put("storageSize", storageStats.get("storageSize"));
        metrics.put("dataSize", storageStats.get("dataSize"));
        metrics.put("indexSize", storageStats.get("indexSize"));
        
        // 文档数量
        metrics.put("totalDocuments", logRepository.count());
        
        return metrics;
    }

    // 标记日志为种子数据
    public void markAsSeed(String id, boolean isSeed) {
        Optional<GenerationLog> logOpt = logRepository.findById(id);
        if (logOpt.isPresent()) {
            GenerationLog logEntry = logOpt.get();
            logEntry.setIsSeed(isSeed);
            logRepository.save(logEntry);
            log.info("日志 {} 已标记为种子: {}", id, isSeed);
        }
    }

    // 清空所有种子数据 (用于防止数据近亲繁殖或重置系统)
    public void clearSeeds() {
        Query query = new Query(Criteria.where("isSeed").is(true));
        Update update = new Update().set("isSeed", false);
        mongoTemplate.updateMulti(query, update, GenerationLog.class);
        log.info("已清空所有种子标记");
    }

    private static final DateTimeFormatter EXPORT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 导出为 CSV 字节流，最多 limit 条（0 = 不限） */
    public byte[] exportCsv(int limit) {
        List<GenerationLog> logs = fetchForExport(limit);
        StringBuilder sb = new StringBuilder();
        sb.append("id,timestamp,domain,complexity,clarityScore,promptLength,compileSuccess,errorType,latencyMs,tokenInput,tokenOutput,codeLengthLines,sourceType\n");
        for (GenerationLog l : logs) {
            sb.append(esc(l.getId())).append(',');
            sb.append(l.getTimestamp() != null ? l.getTimestamp().format(EXPORT_FMT) : "").append(',');
            sb.append(l.getPrompt() != null ? esc(l.getPrompt().getDomain()) : "").append(',');
            sb.append(l.getPrompt() != null && l.getPrompt().getComplexity() != null ? l.getPrompt().getComplexity() : "").append(',');
            sb.append(l.getPrompt() != null && l.getPrompt().getClarityScore() != null ? l.getPrompt().getClarityScore() : "").append(',');
            sb.append(l.getPrompt() != null && l.getPrompt().getLengthChars() != null ? l.getPrompt().getLengthChars() : "").append(',');
            sb.append(l.getCompile() != null && l.getCompile().getSuccess() != null ? l.getCompile().getSuccess() : "").append(',');
            sb.append(l.getCompile() != null ? esc(l.getCompile().getErrorType()) : "").append(',');
            sb.append(l.getGeneration() != null && l.getGeneration().getLatencyMs() != null ? l.getGeneration().getLatencyMs() : "").append(',');
            sb.append(l.getGeneration() != null && l.getGeneration().getTokenInput() != null ? l.getGeneration().getTokenInput() : "").append(',');
            sb.append(l.getGeneration() != null && l.getGeneration().getTokenOutput() != null ? l.getGeneration().getTokenOutput() : "").append(',');
            sb.append(l.getGeneration() != null && l.getGeneration().getCodeLengthLines() != null ? l.getGeneration().getCodeLengthLines() : "").append(',');
            sb.append(esc(l.getSourceType())).append('\n');
        }
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    /** 导出为 JSON 字节流，最多 limit 条（0 = 不限） */
    public byte[] exportJson(int limit) {
        List<GenerationLog> logs = fetchForExport(limit);
        StringBuilder sb = new StringBuilder("[\n");
        DateTimeFormatter fmt = EXPORT_FMT;
        for (int i = 0; i < logs.size(); i++) {
            GenerationLog l = logs.get(i);
            sb.append("  {");
            sb.append("\"id\":").append(jsonStr(l.getId())).append(',');
            sb.append("\"timestamp\":").append(l.getTimestamp() != null ? jsonStr(l.getTimestamp().format(fmt)) : "null").append(',');
            sb.append("\"domain\":").append(l.getPrompt() != null ? jsonStr(l.getPrompt().getDomain()) : "null").append(',');
            sb.append("\"complexity\":").append(l.getPrompt() != null && l.getPrompt().getComplexity() != null ? l.getPrompt().getComplexity() : "null").append(',');
            sb.append("\"clarityScore\":").append(l.getPrompt() != null && l.getPrompt().getClarityScore() != null ? l.getPrompt().getClarityScore() : "null").append(',');
            sb.append("\"compileSuccess\":").append(l.getCompile() != null && l.getCompile().getSuccess() != null ? l.getCompile().getSuccess() : "null").append(',');
            sb.append("\"errorType\":").append(l.getCompile() != null ? jsonStr(l.getCompile().getErrorType()) : "null").append(',');
            sb.append("\"latencyMs\":").append(l.getGeneration() != null && l.getGeneration().getLatencyMs() != null ? l.getGeneration().getLatencyMs() : "null").append(',');
            sb.append("\"tokenOutput\":").append(l.getGeneration() != null && l.getGeneration().getTokenOutput() != null ? l.getGeneration().getTokenOutput() : "null").append(',');
            sb.append("\"sourceType\":").append(jsonStr(l.getSourceType()));
            sb.append('}');
            if (i < logs.size() - 1) sb.append(',');
            sb.append('\n');
        }
        sb.append(']');
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private List<GenerationLog> fetchForExport(int limit) {
        Query q = new Query().with(Sort.by(Sort.Direction.DESC, "timestamp"));
        if (limit > 0) q.limit(limit);
        return mongoTemplate.find(q, GenerationLog.class);
    }

    private String esc(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private String jsonStr(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
