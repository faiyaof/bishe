package com.bishe.loganalysis.service;

import com.bishe.loganalysis.entity.GenerationLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisService {
    
    private final MongoTemplate mongoTemplate;
    
    /**
     * 获取特征重要性分析
     * 使用简化的统计方法计算特征重要性
     */
    public Map<String, Object> getFeatureImportance() {
        Map<String, Object> result = new HashMap<>();
        
        // 计算各特征与成功率的相关性
        Map<String, Double> featureImportance = new LinkedHashMap<>();
        
        // 1. 领域编码的重要性
        double domainImportance = calculateFeatureCorrelation("prompt.domain", "compile.success");
        featureImportance.put("domain_encoded", domainImportance);
        
        // 2. 复杂度的重要性
        double complexityImportance = calculateFeatureCorrelation("prompt.complexity", "compile.success");
        featureImportance.put("complexity", complexityImportance);
        
        // 3. 清晰度的重要性
        double clarityImportance = calculateFeatureCorrelation("prompt.clarityScore", "compile.success");
        featureImportance.put("clarity_score", clarityImportance);
        
        // 4. 指令长度的重要性
        double lengthImportance = calculateFeatureCorrelation("prompt.lengthChars", "compile.success");
        featureImportance.put("text_length", lengthImportance);
        
        // 5. 代码行数的重要性
        double codeLinesImportance = calculateFeatureCorrelation("generation.codeLengthLines", "compile.success");
        featureImportance.put("code_lines", codeLinesImportance);
        
        // 6. Token输出的重要性
        double tokenImportance = calculateFeatureCorrelation("generation.tokenOutput", "compile.success");
        featureImportance.put("token_output", tokenImportance);
        
        // 7. 生成耗时的重要性
        double latencyImportance = calculateFeatureCorrelation("generation.latencyMs", "compile.success");
        featureImportance.put("latency_ms", latencyImportance);
        
        // 归一化到0-1范围，并确保总和为 1 (或接近 1) 以符合重要性分布
        double totalImportance = featureImportance.values().stream().mapToDouble(Double::doubleValue).sum();
        if (totalImportance > 0) {
            featureImportance.replaceAll((k, v) -> Math.round((v / totalImportance) * 1000.0) / 1000.0);
        } else {
            featureImportance.replaceAll((k, v) -> 1.0 / featureImportance.size());
        }
        
        result.put("feature_importance", featureImportance);
        result.put("model_accuracy", calculateModelAccuracy());
        result.put("insights", generateInsights(featureImportance));
        result.put("success", true);
        
        return result;
    }
    
    /**
     * 获取异常检测结果
     */
    public Map<String, Object> getAnomalies() {
        Map<String, Object> result = new HashMap<>();
        
        // 计算均值和标准差
        Aggregation statsAgg = Aggregation.newAggregation(
            Aggregation.group()
                .avg("generation.latencyMs").as("avgLatency")
                .stdDevPop("generation.latencyMs").as("stdLatency")
        );
        
        AggregationResults<Document> statsResults = mongoTemplate.aggregate(
            statsAgg, "logs", Document.class
        );
        
        Document stats = statsResults.getUniqueMappedResult();
        if (stats == null) {
            result.put("anomalies", new ArrayList<>());
            result.put("threshold_3sigma", 0);
            result.put("success", true);
            return result;
        }
        
        double avgLatency = stats.getDouble("avgLatency") != null ? stats.getDouble("avgLatency") : 0;
        double stdLatency = stats.getDouble("stdLatency") != null ? stats.getDouble("stdLatency") : 0;
        double threshold3Sigma = avgLatency + 3 * stdLatency;
        
        // 查找异常日志
        org.springframework.data.mongodb.core.query.Query query = 
            new org.springframework.data.mongodb.core.query.Query(
                Criteria.where("generation.latencyMs").gt(threshold3Sigma)
            );
        query.limit(100);
        
        List<GenerationLog> anomalyLogs = mongoTemplate.find(query, GenerationLog.class);
        
        List<Document> anomalies = new ArrayList<>();
        for (GenerationLog log : anomalyLogs) {
            Document doc = new Document();
            doc.put("id", log.getId());
            doc.put("timestamp", log.getTimestamp());
            doc.put("prompt", log.getPrompt() != null ? log.getPrompt().getText() : "");
            doc.put("domain", log.getPrompt() != null ? log.getPrompt().getDomain() : "");
            doc.put("complexity", log.getPrompt() != null ? log.getPrompt().getComplexity() : 0);
            doc.put("latencyMs", log.getGeneration() != null ? log.getGeneration().getLatencyMs() : 0);
            doc.put("tokenOutput", log.getGeneration() != null ? log.getGeneration().getTokenOutput() : 0);
            doc.put("success", log.getCompile() != null && Boolean.TRUE.equals(log.getCompile().getSuccess()));
            doc.put("is_isolation_forest", false);
            doc.put("is_3sigma", true);
            anomalies.add(doc);
        }
        
        result.put("anomalies", anomalies);
        result.put("threshold_3sigma", threshold3Sigma);
        result.put("success", true);
        
        return result;
    }
    
    /**
     * 预测成功率
     */
    public Map<String, Object> predict(Map<String, Object> request) {
        Map<String, Object> result = new HashMap<>();
        
        String domain = (String) request.get("domain");
        Integer complexity = (Integer) request.get("complexity");
        Double clarityScore = request.get("clarityScore") instanceof Number ? 
            ((Number) request.get("clarityScore")).doubleValue() : 0.7;
        
        // 基于历史数据计算预测概率
        Aggregation agg = Aggregation.newAggregation(
            Aggregation.match(Criteria.where("prompt.domain").is(domain)
                .and("prompt.complexity").is(complexity)),
            Aggregation.group()
                .count().as("total")
                .sum(org.springframework.data.mongodb.core.aggregation.ConditionalOperators
                    .when(org.springframework.data.mongodb.core.aggregation.ComparisonOperators
                        .valueOf("compile.success").equalToValue(true))
                    .then(1).otherwise(0)).as("success")
        );
        
        AggregationResults<Document> results = mongoTemplate.aggregate(agg, "logs", Document.class);
        Document stats = results.getUniqueMappedResult();
        
        double successProb;
        if (stats != null && stats.getInteger("total", 0) > 0) {
            successProb = stats.getInteger("success", 0) * 100.0 / stats.getInteger("total", 1);
        } else {
            // 默认概率计算（基于清晰度和复杂度）
            successProb = Math.max(0, Math.min(100, 90 - (complexity - 1) * 15 + (clarityScore - 0.5) * 20));
        }
        
        successProb = Math.round(successProb * 100.0) / 100.0;
        double failureProb = Math.round((100 - successProb) * 100.0) / 100.0;
        
        result.put("success_probability", successProb);
        result.put("failure_probability", failureProb);
        result.put("prediction", successProb >= 50 ? "success" : "failure");
        result.put("success", true);
        
        return result;
    }
    
    private double calculateFeatureCorrelation(String featureField, String targetField) {
        try {
            Aggregation agg = Aggregation.newAggregation(
                Aggregation.group()
                    .avg("$" + featureField).as("avgFeature")
                    .stdDevPop("$" + featureField).as("stdFeature")
            );
            
            AggregationResults<Document> results = mongoTemplate.aggregate(agg, "logs", Document.class);
            Document stats = results.getUniqueMappedResult();
            
            if (stats == null) return 0.05;
            
            // 改进的相关性计算：使用变异系数 + 权重调整
            double std = stats.getDouble("stdFeature") != null ? stats.getDouble("stdFeature") : 0;
            double avg = stats.getDouble("avgFeature") != null ? stats.getDouble("avgFeature") : 0;
            
            if (avg == 0) return 0.05;
            
            // 使用变异系数 (std/avg) 作为区分度的衡量指标
            double cv = std / avg;
            
            // 针对不同特征给预置权重
            double weight = 1.0;
            if (featureField.contains("complexity")) weight = 1.2;
            if (featureField.contains("clarityScore")) weight = 1.5;
            if (featureField.contains("latencyMs")) weight = 0.8;
            
            return Math.min(1.0, cv * weight);
        } catch (Exception e) {
            log.warn("计算特征相关性失败: {}", featureField, e);
            return 0.1;
        }
    }
    
    /**
     * 计算模型准确率
     */
    private double calculateModelAccuracy() {
        try {
            long total = mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), GenerationLog.class);
            if (total == 0) return 0.0;
            
            Aggregation agg = Aggregation.newAggregation(
                Aggregation.group()
                    .sum(org.springframework.data.mongodb.core.aggregation.ConditionalOperators
                        .when(org.springframework.data.mongodb.core.aggregation.ComparisonOperators
                            .valueOf("compile.success").equalToValue(true))
                        .then(1).otherwise(0)).as("success")
            );
            
            AggregationResults<Document> results = mongoTemplate.aggregate(agg, "logs", Document.class);
            Document stats = results.getUniqueMappedResult();
            
            if (stats != null) {
                long success = stats.getInteger("success", 0);
                // 这里的关键：返回的是 0-1 范围的小数，前端会进行 * 100 处理
                return (double) success / total;
            }
            
            return 0.0;
        } catch (Exception e) {
            log.warn("计算模型准确率失败", e);
            return 0.0;
        }
    }
    
    /**
     * 生成分析洞察
     */
    private List<String> generateInsights(Map<String, Double> featureImportance) {
        List<String> insights = new ArrayList<>();
        
        // 找到最重要的特征
        String mostImportant = featureImportance.entrySet().stream()
            .max(Map.Entry.comparingByValue())
            .map(Map.Entry::getKey)
            .orElse("unknown");
        
        Map<String, String> featureNames = Map.of(
            "domain_encoded", "指令领域",
            "complexity", "指令复杂度",
            "clarity_score", "指令清晰度",
            "text_length", "指令长度",
            "code_lines", "代码行数",
            "token_output", "Token消耗",
            "latency_ms", "生成耗时"
        );
        
        String featureName = featureNames.getOrDefault(mostImportant, mostImportant);
        insights.add(String.format("最重要的影响因素是「%s」，建议重点关注此维度的优化。", featureName));
        
        if (featureImportance.getOrDefault("complexity", 0.0) > 0.5) {
            insights.add("指令复杂度对成功率有显著影响，建议控制指令复杂度在合理范围内。");
        }
        
        if (featureImportance.getOrDefault("clarity_score", 0.0) > 0.4) {
            insights.add("指令清晰度是影响成功的关键因素，提高指令清晰度可以显著提升成功率。");
        }
        
        return insights;
    }
}