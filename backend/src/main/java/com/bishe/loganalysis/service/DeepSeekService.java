package com.bishe.loganalysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Slf4j
@Service
public class DeepSeekService {

    @Value("${deepseek.api.key:sk-8f389a7efa9b4a3f84d247aa48519ac5}")
    private String apiKey;

    @Value("${deepseek.api.url:https://api.deepseek.com/v1/chat/completions}")
    private String apiUrl;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public DeepSeekService() {
        this.restTemplate = new RestTemplate();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 智能分析日志数据
     */
    public Map<String, Object> analyzeLogs(String logSummary) {
        String prompt = String.format("""
            你是一个专业的代码生成分析专家。请分析以下测试用例生成日志数据，并提供详细的分析报告。
            
            日志数据摘要：
            %s
            
            请从以下角度进行分析：
            1. 整体趋势分析
            2. 成功率影响因素
            3. 性能瓶颈识别
            4. 优化建议
            5. 潜在风险预警
            
            请用JSON格式返回分析结果，包含：
            - summary: 总体摘要
            - trends: 趋势分析
            - factors: 影响因素分析
            - bottlenecks: 瓶颈识别
            - recommendations: 优化建议列表
            - risks: 风险预警列表
            """, logSummary);

        return callDeepSeekApi(prompt);
    }

    /**
     * 生成优化建议
     */
    public Map<String, Object> generateOptimizationSuggestions(Map<String, Object> analysisData) {
        String dataJson;
        try {
            dataJson = objectMapper.writeValueAsString(analysisData);
        } catch (Exception e) {
            dataJson = analysisData.toString();
        }

        String prompt = String.format("""
            基于以下代码生成系统的分析数据，请生成具体的优化建议。
            
            分析数据：
            %s
            
            请提供：
            1. 针对成功率提升的建议
            2. 针对性能优化的建议
            3. 针对资源使用的建议
            4. 针对代码质量的建议
            5. 优先级排序的行动计划
            
            请用JSON格式返回，包含：
            - successOptimization: 成功率优化建议列表
            - performanceOptimization: 性能优化建议列表
            - resourceOptimization: 资源优化建议列表
            - qualityImprovement: 质量改进建议列表
            - actionPlan: 行动计划（按优先级排序）
            """, dataJson);

        return callDeepSeekApi(prompt);
    }

    /**
     * 智能问答
     */
    public String askQuestion(String question, String context) {
        String prompt = String.format("""
            你是一个代码生成和测试用例分析领域的专家助手。
            
            背景信息：
            %s
            
            用户问题：
            %s
            
            请提供详细、专业的回答。如果涉及数据分析，请给出具体的数据支撑。
            """, context, question);

        Map<String, Object> response = callDeepSeekApi(prompt);
        if (response.containsKey("content")) {
            return (String) response.get("content");
        }
        return "抱歉，无法处理您的问题。";
    }

    /**
     * 预测代码生成成功率
     */
    public Map<String, Object> predictWithAI(Map<String, Object> inputFeatures) {
        String featuresJson;
        try {
            featuresJson = objectMapper.writeValueAsString(inputFeatures);
        } catch (Exception e) {
            featuresJson = inputFeatures.toString();
        }

        String prompt = String.format("""
            基于以下代码生成任务的特征，预测其成功率。
            
            输入特征：
            %s
            
            请分析这些特征对成功率的影响，并提供：
            1. 成功概率估计（0-100%）
            2. 主要影响因素
            3. 提高成功率的建议
            4. 可能的风险点
            
            请用JSON格式返回，包含：
            - probability: 成功概率
            - confidence: 预测置信度
            - factors: 影响因素分析
            - suggestions: 改进建议
            - risks: 风险点
            """, featuresJson);

        return callDeepSeekApi(prompt);
    }

    /**
     * 分析异常模式
     */
    public Map<String, Object> analyzeAnomalyPatterns(List<Map<String, Object>> anomalies) {
        String anomaliesJson;
        try {
            anomaliesJson = objectMapper.writeValueAsString(anomalies);
        } catch (Exception e) {
            anomaliesJson = anomalies.toString();
        }

        String prompt = String.format("""
            请分析以下异常代码生成日志，识别异常模式和根本原因。
            
            异常日志：
            %s
            
            请提供：
            1. 异常模式分类
            2. 根本原因分析
            3. 预防措施建议
            4. 监控指标建议
            
            请用JSON格式返回，包含：
            - patterns: 异常模式列表
            - rootCauses: 根本原因分析
            - preventions: 预防措施
            - monitoringMetrics: 建议监控的指标
            """, anomaliesJson);

        return callDeepSeekApi(prompt);
    }

    /**
     * 智能提示词优化 (Prompt Optimization)
     */
    public Map<String, Object> optimizePrompt(String originalPrompt, String context) {
        String prompt = String.format("""
            你是一个提示词工程专家。请优化以下大模型代码生成的提示词(Prompt)，使其更清晰、更结构化，并提高生成代码的质量和编译成功率。
            
            原始提示词：
            %s
            
            上下文/失败历史（可选）：
            %s
            
            请提供：
            1. 优化后的提示词（使用结构化框架，如 Role + Context + Task + Constraints）
            2. 优化的核心逻辑解释
            3. 针对该 Prompt 的潜在风险提示
            
            请用JSON格式返回，包含：
            - optimizedPrompt: 优化后的提示词内容
            - improvements: 优化的重点说明列表
            - risks: 仍需注意的风险点
            """, originalPrompt, context != null ? context : "无");

        return callDeepSeekApi(prompt);
    }

    /**
     * 调用DeepSeek API
     */
    private Map<String, Object> callDeepSeekApi(String prompt) {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "deepseek-chat");
            requestBody.put("messages", Arrays.asList(
                Map.of("role", "system", "content", "你是一个专业的代码生成分析专家，擅长分析测试用例生成数据并提供优化建议。"),
                Map.of("role", "user", "content", prompt)
            ));
            requestBody.put("temperature", 0.7);
            requestBody.put("max_tokens", 2000);

            // 设置请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            // 发送请求
            log.info("调用DeepSeek API...");
            ResponseEntity<String> response = restTemplate.exchange(
                apiUrl,
                HttpMethod.POST,
                request,
                String.class
            );

            // 解析响应
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode rootNode = objectMapper.readTree(response.getBody());
                JsonNode choices = rootNode.path("choices");

                if (choices.isArray() && choices.size() > 0) {
                    String content = choices.get(0).path("message").path("content").asText();

                    result.put("success", true);
                    result.put("content", content);
                    result.put("rawResponse", response.getBody());

                    // 尝试解析JSON内容
                    try {
                        // 提取JSON部分
                        String jsonContent = extractJsonFromContent(content);
                        if (jsonContent != null) {
                            JsonNode jsonNode = objectMapper.readTree(jsonContent);
                            result.put("parsedContent", objectMapper.convertValue(jsonNode, Map.class));
                        }
                    } catch (Exception e) {
                        log.warn("无法解析AI返回的JSON内容", e);
                    }
                }
            } else {
                result.put("success", false);
                result.put("error", "API调用失败: " + response.getStatusCode());
            }

        } catch (Exception e) {
            log.error("DeepSeek API调用失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 从内容中提取JSON
     */
    private String extractJsonFromContent(String content) {
        if (content == null) return null;

        // 查找JSON块
        int startIndex = content.indexOf('{');
        int endIndex = content.lastIndexOf('}');

        if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
            return content.substring(startIndex, endIndex + 1);
        }

        return null;
    }

    /**
     * 检查API连接状态
     */
    public Map<String, Object> checkApiStatus() {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            Map<String, Object> testResponse = callDeepSeekApi("请回复'连接成功'");
            result.put("connected", Boolean.TRUE.equals(testResponse.get("success")));
            result.put("message", testResponse.get("success") != null ? "API连接正常" : "API连接失败");
            result.put("details", testResponse);
        } catch (Exception e) {
            result.put("connected", false);
            result.put("message", "API连接异常: " + e.getMessage());
        }

        return result;
    }
}
