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
        long seedCount = logRepository.countByIsSeed(true); // 新增：统计种子数据量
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
            .seedCount(seedCount) // 新增字段
            .successRate(Math.round(successRate * 100.0) / 100.0)
            .avgLatency(avgLatency != null ? Math.round(avgLatency * 100.0) / 100.0 : 0.0)
            .avgTokenOutput(avgTokenOutput != null ? Math.round(avgTokenOutput * 100.0) / 100.0 : 0.0)
            .build();
    }
    
    // 按领域统计成功率
    public List<Document> getSuccessRateByDomain() {
        Aggregation aggregation = Aggregation.newAggregation(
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
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        return results.getMappedResults();
    }
    
    // 按数据来源统计
    public List<Document> getStatsBySourceType() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.group("sourceType")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1)
                    .otherwise(0))
                .as("success")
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
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        return results.getMappedResults();
    }
    
    // 按复杂度统计
    public List<Document> getStatsByComplexity() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.group("prompt.complexity")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1)
                    .otherwise(0))
                .as("success")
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
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        return results.getMappedResults();
    }
    
    // 高频错误统计
    public List<Document> getErrorDistribution() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.match(Criteria.where("compile.success").is(false)),
            Aggregation.group("compile.errorType")
                .count().as("count"),
            Aggregation.project()
                .andExpression("_id").as("errorType")
                .andExpression("count").as("count"),
            Aggregation.sort(Sort.Direction.DESC, "count"),
            Aggregation.limit(10)
        );
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        return results.getMappedResults();
    }
    
    // 清晰度与成功率关系
    public List<Document> getClarityVsSuccess() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.bucket("prompt.clarityScore")
                .withBoundaries(0, 0.2, 0.4, 0.6, 0.8, 1.01)
                .withDefaultBucket("other")
                .andOutputCount().as("total")
                .andOutput(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1)
                    .otherwise(0))
                .sum().as("success"),
            Aggregation.project()
                .andExpression("round(_id * 100)").as("clarityMin")
                .andExpression("round((_id + 0.2) * 100)").as("clarityMax")
                .andExpression("total").as("total")
                .andExpression("success").as("success")
                .andExpression("round(success * 100.0 / total, 2)").as("successRate")
        );
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        return results.getMappedResults();
    }
    
    // Token消耗分布
    public List<Document> getTokenDistribution() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.bucket("generation.tokenOutput")
                .withBoundaries(0, 50, 150, 300, 500, 10000)
                .withDefaultBucket("other")
                .andOutputCount().as("count"),
            Aggregation.project()
                .andExpression("_id").as("range")
                .andExpression("count").as("count")
        );
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        List<Document> mapped = results.getMappedResults();
        for (Document doc : mapped) {
            Object range = doc.get("range");
            if (range instanceof Number) {
                int val = ((Number) range).intValue();
                String label = switch (val) {
                    case 0 -> "<50";
                    case 50 -> "50-150";
                    case 150 -> "150-300";
                    case 300 -> "300-500";
                    case 500 -> ">500";
                    default -> "其他";
                };
                doc.put("name", label);
            } else {
                doc.put("name", "其他");
            }
        }
        
        return mapped;
    }
    
    // 代码长度与失败率分析
    public List<Document> getCodeLengthVsFailure() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.bucket("generation.codeLengthLines")
                .withBoundaries(0, 20, 50, 100, 10000)
                .withDefaultBucket("other")
                .andOutputCount().as("total")
                .andOutput(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(false))
                    .then(1)
                    .otherwise(0))
                .sum().as("failed"),
            Aggregation.project()
                .andExpression("_id").as("range")
                .andExpression("total").as("total")
                .andExpression("failed").as("failed")
                .andExpression("round(failed * 100.0 / total, 2)").as("failureRate")
        );
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        List<Document> mapped = results.getMappedResults();
        for (Document doc : mapped) {
            Object range = doc.get("range");
            if (range instanceof Number) {
                int val = ((Number) range).intValue();
                String label = switch (val) {
                    case 0 -> "<20行";
                    case 20 -> "20-50行";
                    case 50 -> "50-100行";
                    case 100 -> ">100行";
                    default -> "其他";
                };
                doc.put("name", label);
            } else {
                doc.put("name", "其他");
            }
        }
        
        return mapped;
    }
    
    // 耗时分布分析
    public List<Document> getLatencyDistribution() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.bucket("generation.latencyMs")
                .withBoundaries(0, 500, 1000, 2000, 5000, 100000)
                .withDefaultBucket("other")
                .andOutputCount().as("count"),
            Aggregation.project()
                .andExpression("_id").as("range")
                .andExpression("count").as("count")
        );
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        List<Document> mapped = results.getMappedResults();
        for (Document doc : mapped) {
            Object range = doc.get("range");
            if (range instanceof Number) {
                int val = ((Number) range).intValue();
                String label = switch (val) {
                    case 0 -> "<500ms";
                    case 500 -> "500-1000ms";
                    case 1000 -> "1-2s";
                    case 2000 -> "2-5s";
                    case 5000 -> ">5s";
                    default -> "其他";
                };
                doc.put("name", label);
            } else {
                doc.put("name", "其他");
            }
        }
        
        return mapped;
    }
    
    // 领域-复杂度矩阵
    public List<Document> getDomainComplexityMatrix() {
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.group("prompt.domain", "prompt.complexity")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("compile.success").equalToValue(true))
                    .then(1)
                    .otherwise(0))
                .as("success")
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
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        return results.getMappedResults();
    }
    
    // 时间序列分析
    public List<Document> getTimeSeries(String interval) {
        String dateFormat;
        switch (interval) {
            case "hour":
                dateFormat = "%Y-%m-%d %H:00";
                break;
            case "month":
                dateFormat = "%Y-%m";
                break;
            default:
                dateFormat = "%Y-%m-%d";
        }
        
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.project()
                .and(DateOperators.DateToString.dateOf("timestamp").toString(dateFormat)).as("date")
                .and("compile.success").as("success")
                .and("generation.latencyMs").as("latency")
                .and("generation.tokenOutput").as("tokens"),
            Aggregation.group("date")
                .count().as("total")
                .sum(ConditionalOperators.when(ComparisonOperators.valueOf("success").equalToValue(true))
                    .then(1)
                    .otherwise(0))
                .as("success")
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
        
        AggregationResults<Document> results = mongoTemplate.aggregate(
            aggregation, "logs", Document.class
        );
        
        return results.getMappedResults();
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
}
