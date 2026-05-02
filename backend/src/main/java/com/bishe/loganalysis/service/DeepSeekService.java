package com.bishe.loganalysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
public class DeepSeekService {
    private static final Logger log = LoggerFactory.getLogger(DeepSeekService.class);

    @Value("${deepseek.api.key:}")
    private String apiKey;

    @Value("${deepseek.api.url:https://api.deepseek.com/v1/chat/completions}")
    private String apiUrl;

    private final LogAsyncWriter logAsyncWriter;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DeepSeekService(LogAsyncWriter logAsyncWriter) {
        this.logAsyncWriter = logAsyncWriter;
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
     * 调用DeepSeek API (核心方法，支持是否记录审计日志)
     */
    private Map<String, Object> callDeepSeekApi(String prompt) {
        return callDeepSeekApi(prompt, true); // 默认开启审计
    }

    private Map<String, Object> callDeepSeekApi(String prompt, boolean logInternal) {
        Map<String, Object> result = new LinkedHashMap<>();
        long startTime = System.currentTimeMillis();
        boolean success = false;
        String content = null;
        int promptTokens = 0;
        int completionTokens = 0;
        String errorMessage = null;

        try {
            if (apiKey == null || apiKey.isBlank()) {
                result.put("success", false);
                result.put("error", "DeepSeek API key未配置");
                result.put("message", "DeepSeek API key未配置");
                result.put("content", "DeepSeek API key未配置");
                result.put("promptTokens", 0);
                result.put("completionTokens", 0);
                result.put("totalTokens", 0);
                result.put("duration", System.currentTimeMillis() - startTime);
                if (logInternal) {
                    log.warn("DeepSeek API key未配置，跳过外部调用");
                }
                return result;
            }

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "deepseek-chat");
            requestBody.put("messages", Arrays.asList(
                Map.of("role", "system", "content", "你是一个专业的代码生成分析专家。你必须且只能返回纯粹的、合法的 JSON 对象。不要使用 markdown 代码块包裹，不要返回任何解释性文字或代码注释。"),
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
                
                // 提取 Token 使用情况
                JsonNode usage = rootNode.path("usage");
                if (!usage.isMissingNode()) {
                    promptTokens = usage.path("prompt_tokens").asInt();
                    completionTokens = usage.path("completion_tokens").asInt();
                }

                JsonNode choices = rootNode.path("choices");
                if (choices.isArray() && choices.size() > 0) {
                    content = choices.get(0).path("message").path("content").asText();

                    result.put("success", true);
                    result.put("content", content);
                    result.put("rawResponse", response.getBody());
                    success = true;

                    // 尝试解析JSON内容
                    try {
                        // 提取JSON部分
                        String jsonContent = extractJsonFromContent(content);
                        if (jsonContent != null) {
                            JsonNode jsonNode = objectMapper.readTree(jsonContent);
                            result.put("parsedContent", objectMapper.convertValue(jsonNode, Map.class));
                        }
                    } catch (Exception e) {
                        log.warn("无法解析AI返回的JSON内容: {}", e.getMessage());
                    }
                }
            } else {
                errorMessage = "API调用失败: " + response.getStatusCode();
                result.put("success", false);
                result.put("error", errorMessage);
            }

        } catch (Exception e) {
            log.error("DeepSeek API调用失败: {}", e.getMessage());
            errorMessage = e.getMessage();
            result.put("success", false);
            result.put("error", errorMessage);
        } finally {
            long latencyMs = System.currentTimeMillis() - startTime;
            // 只有在非静默模式下才异步记录日志
            if (logInternal) {
                logAsyncWriter.saveInternalLog(prompt, content, latencyMs, promptTokens, completionTokens, success, errorMessage);
            }
        }

        return result;
    }

    /**
     * 从内容中提取JSON (采用多重清洗策略)
     */
    private String extractJsonFromContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            return "{}";
        }

        String text = content.trim();

        // 策略 1: 尝试提取 markdown 代码块中的内容 (优先处理 ```json)
        if (text.contains("```json")) {
            int start = text.indexOf("```json") + 7;
            int end = text.indexOf("```", start);
            if (end != -1) {
                return text.substring(start, end).trim();
            }
        }

        // 策略 2: Fallback，直接寻找第一个 '{' 和最后一个 '}'
        int firstBrace = text.indexOf('{');
        int lastBrace = text.lastIndexOf('}');
        if (firstBrace != -1 && lastBrace != -1 && firstBrace <= lastBrace) {
            return text.substring(firstBrace, lastBrace + 1);
        }

        // 策略 3: 处理返回的是 JSON 数组的情况 [...]
        int firstBracket = text.indexOf('[');
        int lastBracket = text.lastIndexOf(']');
        if (firstBracket != -1 && lastBracket != -1 && firstBracket <= lastBracket) {
            return text.substring(firstBracket, lastBracket + 1);
        }

        // 如果都失败了，原样返回，交由 Jackson 报错
        return text;
    }

    /**
     * 检查API连接状态
     */
    public Map<String, Object> checkApiStatus() {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            // 健康检查请求使用“静默模式”，不记录审计日志
            Map<String, Object> testResponse = callDeepSeekApi("请回复'连接成功'", false);
            boolean connected = Boolean.TRUE.equals(testResponse.get("success"));
            result.put("connected", connected);
            result.put("message", connected ? "API连接正常" : "API连接失败");
            result.put("details", testResponse);
        } catch (Exception e) {
            result.put("connected", false);
            result.put("message", "API连接异常: " + e.getMessage());
        }

        return result;
    }
}
