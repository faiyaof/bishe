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
public class AccuracyValidationService {

    private final MongoTemplate mongoTemplate;
    private final AnalysisService analysisService;

    /**
     * 验证分析准确性：预测 vs 实际
     */
    public Map<String, Object> validatePredictionAccuracy() {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            // 获取所有日志并先打散，避免按插入顺序切分带来偏差
            List<GenerationLog> allLogs = new ArrayList<>(mongoTemplate.findAll(GenerationLog.class));
            Collections.shuffle(allLogs, new java.util.Random(42));

            if (allLogs.size() < 20) {
                result.put("success", false);
                result.put("message", "数据量不足，至少需要20条记录进行验证");
                return result;
            }

            // 分割数据集：80%训练，20%测试
            int splitIndex = (int) (allLogs.size() * 0.8);
            List<GenerationLog> trainLogs = allLogs.subList(0, splitIndex);
            List<GenerationLog> testLogs = allLogs.subList(splitIndex, allLogs.size());

            // 对测试集进行预测并验证
            int correctPredictions = 0;
            int totalPredictions = testLogs.size();
            List<Map<String, Object>> predictionDetails = new ArrayList<>();

            for (GenerationLog log : testLogs) {
                if (log.getPrompt() == null || log.getCompile() == null) continue;

                // 构建预测请求
                Map<String, Object> predictRequest = new HashMap<>();
                predictRequest.put("domain", log.getPrompt().getDomain());
                predictRequest.put("complexity", log.getPrompt().getComplexity());
                predictRequest.put("clarityScore", log.getPrompt().getClarityScore());
                predictRequest.put("clarity_score", log.getPrompt().getClarityScore());
                predictRequest.put("textLength", log.getPrompt().getLengthChars());
                predictRequest.put("text_length", log.getPrompt().getLengthChars());

                // 获取预测结果
                Map<String, Object> prediction = analysisService.predict(predictRequest);
                String predictedResult = (String) prediction.get("prediction");
                boolean actualResult = Boolean.TRUE.equals(log.getCompile().getSuccess());

                // 判断预测是否正确
                boolean isCorrect = (predictedResult.equals("success") && actualResult) ||
                                   (predictedResult.equals("failure") && !actualResult);

                if (isCorrect) correctPredictions++;

                // 记录详情
                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("domain", log.getPrompt().getDomain());
                detail.put("complexity", log.getPrompt().getComplexity());
                detail.put("predictedResult", predictedResult);
                detail.put("predictedProbability", prediction.get("success_probability"));
                detail.put("actualResult", actualResult);
                detail.put("isCorrect", isCorrect);
                predictionDetails.add(detail);
            }

            // 计算准确率
            double accuracy = totalPredictions > 0 ? (correctPredictions * 100.0 / totalPredictions) : 0;

            // 计算混淆矩阵
            Map<String, Integer> confusionMatrix = calculateConfusionMatrix(predictionDetails);

            // 计算精确率、召回率、F1分数
            Map<String, Double> metrics = calculateMetrics(confusionMatrix);

            result.put("testName", "分析准确性验证");
            result.put("totalRecords", allLogs.size());
            result.put("trainRecords", trainLogs.size());
            result.put("testRecords", testLogs.size());
            result.put("correctPredictions", correctPredictions);
            result.put("totalPredictions", totalPredictions);
            result.put("accuracy", Math.round(accuracy * 100.0) / 100.0);
            result.put("confusionMatrix", confusionMatrix);
            result.put("metrics", metrics);
            result.put("predictionDetails", predictionDetails);
            result.put("success", true);
            result.put("evaluation", evaluateAccuracy(accuracy));

        } catch (Exception e) {
            log.error("准确性验证失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 特征重要性验证
     */
    public Map<String, Object> validateFeatureImportance() {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            // 获取特征重要性分析结果
            Map<String, Object> featureAnalysis = analysisService.getFeatureImportance();

            if (!Boolean.TRUE.equals(featureAnalysis.get("success"))) {
                result.put("success", false);
                result.put("message", "特征重要性分析失败");
                return result;
            }

            @SuppressWarnings("unchecked")
            Map<String, Double> featureImportance = (Map<String, Double>) featureAnalysis.get("feature_importance");

            // 验证各特征与成功率的相关性
            Map<String, Object> correlationValidation = new LinkedHashMap<>();

            for (Map.Entry<String, Double> entry : featureImportance.entrySet()) {
                String feature = entry.getKey();
                Double importance = entry.getValue();

                // 计算该特征高值和低值的成功率差异
                double successRateDiff = calculateSuccessRateDifference(feature);

                Map<String, Object> featureValidation = new LinkedHashMap<>();
                featureValidation.put("importance", importance);
                featureValidation.put("successRateDifference", Math.round(successRateDiff * 100.0) / 100.0);
                featureValidation.put("isValid", Math.abs(successRateDiff) > 5); // 差异大于5%认为有效

                correlationValidation.put(feature, featureValidation);
            }

            // 计算验证通过的特征数量
            long validFeatures = correlationValidation.values().stream()
                .filter(v -> {
                    Map<String, Object> fv = (Map<String, Object>) v;
                    return Boolean.TRUE.equals(fv.get("isValid"));
                })
                .count();

            result.put("testName", "特征重要性验证");
            result.put("featureImportance", featureImportance);
            result.put("correlationValidation", correlationValidation);
            result.put("validFeaturesCount", validFeatures);
            result.put("totalFeaturesCount", featureImportance.size());
            result.put("success", true);

        } catch (Exception e) {
            log.error("特征重要性验证失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 异常检测准确性验证
     */
    public Map<String, Object> validateAnomalyDetection() {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            Map<String, Object> anomalyResult = analysisService.getAnomalies();

            if (!Boolean.TRUE.equals(anomalyResult.get("success"))) {
                result.put("success", false);
                result.put("message", "异常检测失败");
                return result;
            }

            @SuppressWarnings("unchecked")
            List<Document> anomalies = (List<Document>) anomalyResult.get("anomalies");

            // 统计异常中的失败率
            int anomalyCount = anomalies.size();
            int anomalyFailures = 0;

            for (Document doc : anomalies) {
                if (!Boolean.TRUE.equals(doc.get("success"))) {
                    anomalyFailures++;
                }
            }

            double anomalyFailureRate = anomalyCount > 0 ? (anomalyFailures * 100.0 / anomalyCount) : 0;

            // 获取总体失败率
            long totalLogs = mongoTemplate.count(new org.springframework.data.mongodb.core.query.Query(), GenerationLog.class);
            long totalFailures = mongoTemplate.count(
                new org.springframework.data.mongodb.core.query.Query(
                    Criteria.where("compile.success").is(false)
                ),
                GenerationLog.class
            );
            double overallFailureRate = totalLogs > 0 ? (totalFailures * 100.0 / totalLogs) : 0;

            result.put("testName", "异常检测准确性验证");
            result.put("anomalyCount", anomalyCount);
            result.put("anomalyFailures", anomalyFailures);
            result.put("anomalyFailureRate", Math.round(anomalyFailureRate * 100.0) / 100.0);
            result.put("overallFailureRate", Math.round(overallFailureRate * 100.0) / 100.0);
            result.put("enrichmentRatio", Math.round((anomalyFailureRate / Math.max(overallFailureRate, 1)) * 100.0) / 100.0);
            result.put("threshold3Sigma", anomalyResult.get("threshold_3sigma"));
            result.put("success", true);
            result.put("evaluation", evaluateAnomalyDetection(anomalyFailureRate, overallFailureRate));

        } catch (Exception e) {
            log.error("异常检测验证失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 计算混淆矩阵
     */
    private Map<String, Integer> calculateConfusionMatrix(List<Map<String, Object>> predictions) {
        int tp = 0, fp = 0, tn = 0, fn = 0;

        for (Map<String, Object> pred : predictions) {
            String predicted = (String) pred.get("predictedResult");
            boolean actual = (Boolean) pred.get("actualResult");

            if (predicted.equals("success") && actual) tp++;
            else if (predicted.equals("success") && !actual) fp++;
            else if (predicted.equals("failure") && !actual) tn++;
            else fn++;
        }

        Map<String, Integer> matrix = new LinkedHashMap<>();
        matrix.put("truePositive", tp);
        matrix.put("falsePositive", fp);
        matrix.put("trueNegative", tn);
        matrix.put("falseNegative", fn);

        return matrix;
    }

    /**
     * 计算精确率、召回率、F1分数
     */
    private Map<String, Double> calculateMetrics(Map<String, Integer> confusionMatrix) {
        int tp = confusionMatrix.get("truePositive");
        int fp = confusionMatrix.get("falsePositive");
        int fn = confusionMatrix.get("falseNegative");

        double precision = (tp + fp) > 0 ? (tp * 100.0 / (tp + fp)) : 0;
        double recall = (tp + fn) > 0 ? (tp * 100.0 / (tp + fn)) : 0;
        double f1Score = (precision + recall) > 0 ? (2 * precision * recall / (precision + recall)) : 0;

        Map<String, Double> metrics = new LinkedHashMap<>();
        metrics.put("precision", Math.round(precision * 100.0) / 100.0);
        metrics.put("recall", Math.round(recall * 100.0) / 100.0);
        metrics.put("f1Score", Math.round(f1Score * 100.0) / 100.0);

        return metrics;
    }

    /**
     * 计算特征高低值的成功率差异
     */
    private double calculateSuccessRateDifference(String feature) {
        try {
            String fieldPath = getFieldPath(feature);
            if (fieldPath == null) return 0;

            // 计算高值组的成功率
            Aggregation highAgg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where(fieldPath).exists(true)),
                Aggregation.sort(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, fieldPath)),
                Aggregation.limit(100),
                Aggregation.group()
                    .count().as("total")
                    .sum(org.springframework.data.mongodb.core.aggregation.ConditionalOperators
                        .when(org.springframework.data.mongodb.core.aggregation.ComparisonOperators
                            .valueOf("compile.success").equalToValue(true))
                        .then(1).otherwise(0)).as("success")
            );

            // 计算低值组的成功率
            Aggregation lowAgg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where(fieldPath).exists(true)),
                Aggregation.sort(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.ASC, fieldPath)),
                Aggregation.limit(100),
                Aggregation.group()
                    .count().as("total")
                    .sum(org.springframework.data.mongodb.core.aggregation.ConditionalOperators
                        .when(org.springframework.data.mongodb.core.aggregation.ComparisonOperators
                            .valueOf("compile.success").equalToValue(true))
                        .then(1).otherwise(0)).as("success")
            );

            AggregationResults<Document> highResults = mongoTemplate.aggregate(highAgg, "logs", Document.class);
            AggregationResults<Document> lowResults = mongoTemplate.aggregate(lowAgg, "logs", Document.class);

            Document highStats = highResults.getUniqueMappedResult();
            Document lowStats = lowResults.getUniqueMappedResult();

            double highSuccessRate = 0, lowSuccessRate = 0;

            if (highStats != null && highStats.getInteger("total", 0) > 0) {
                highSuccessRate = highStats.getInteger("success", 0) * 100.0 / highStats.getInteger("total", 1);
            }

            if (lowStats != null && lowStats.getInteger("total", 0) > 0) {
                lowSuccessRate = lowStats.getInteger("success", 0) * 100.0 / lowStats.getInteger("total", 1);
            }

            return highSuccessRate - lowSuccessRate;

        } catch (Exception e) {
            log.warn("计算特征差异失败: {}", feature, e);
            return 0;
        }
    }

    /**
     * 获取特征字段路径
     */
    private String getFieldPath(String feature) {
        Map<String, String> fieldPaths = Map.of(
            "domain_encoded", "prompt.domain",
            "complexity", "prompt.complexity",
            "clarity_score", "prompt.clarityScore",
            "text_length", "prompt.lengthChars",
            "code_lines", "generation.codeLengthLines",
            "token_output", "generation.tokenOutput",
            "latency_ms", "generation.latencyMs"
        );
        return fieldPaths.get(feature);
    }

    /**
     * 评估准确率
     */
    private String evaluateAccuracy(double accuracy) {
        if (accuracy >= 80) {
            return "优秀 - 预测准确率超过80%，分析结果可靠";
        } else if (accuracy >= 70) {
            return "良好 - 预测准确率在70-80%之间，分析结果基本可靠";
        } else if (accuracy >= 60) {
            return "一般 - 预测准确率在60-70%之间，建议增加训练数据";
        } else {
            return "需要改进 - 预测准确率低于60%，需要优化分析模型";
        }
    }

    /**
     * 评估异常检测效果
     */
    private String evaluateAnomalyDetection(double anomalyFailureRate, double overallFailureRate) {
        double enrichmentRatio = anomalyFailureRate / Math.max(overallFailureRate, 1);

        if (enrichmentRatio >= 2) {
            return "优秀 - 异常检测富集比超过2倍，能有效识别问题样本";
        } else if (enrichmentRatio >= 1.5) {
            return "良好 - 异常检测富集比在1.5-2倍之间";
        } else if (enrichmentRatio >= 1) {
            return "一般 - 异常检测富集比在1-1.5倍之间";
        } else {
            return "需要改进 - 异常检测未能有效富集问题样本";
        }
    }
}
