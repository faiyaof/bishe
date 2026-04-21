package com.bishe.loganalysis.service;

import com.bishe.loganalysis.entity.GenerationLog;
import com.bishe.loganalysis.entity.ApiKeyConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProxyService {
    
    private final ApiKeyService apiKeyService;
    private final LogService logService;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    private final Map<String, AtomicLong> rateLimiters = new ConcurrentHashMap<>();
    private static final long RATE_LIMIT = 60;
    
    public ResponseEntity<String> forwardRequest(String proxyKey, String path, HttpMethod method, 
                                                  String requestBody, HttpHeaders originalHeaders) {
        Optional<ApiKeyConfig> configOpt = apiKeyService.getByProxyKey(proxyKey);
        
        if (configOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body("{\"error\": \"无效的代理Key\"}");
        }
        
        ApiKeyConfig config = configOpt.get();
        
        if (!config.getEnabled()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("{\"error\": \"此API Key已被禁用\"}");
        }
        
        if (!checkRateLimit(config.getId())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body("{\"error\": \"请求频率超限，请稍后再试\"}");
        }
        
        String realApiKey = apiKeyService.decryptKey(config.getEncryptedKey());
        String targetUrl = buildTargetUrl(config.getBaseUrl(), config.getProvider(), path);
        
        long startTime = System.currentTimeMillis();
        String requestId = UUID.randomUUID().toString();
        
        try {
            HttpHeaders forwardHeaders = new HttpHeaders();
            originalHeaders.forEach((key, values) -> {
                if (!key.equalsIgnoreCase("Authorization") && !key.equalsIgnoreCase("Host")) {
                    forwardHeaders.put(key, values);
                }
            });
            forwardHeaders.set("Authorization", "Bearer " + realApiKey);
            forwardHeaders.setContentType(MediaType.APPLICATION_JSON);
            forwardHeaders.set("X-Trace-Id", requestId); // 使用 requestId 作为 traceId
            
            HttpEntity<String> requestEntity = new HttpEntity<>(requestBody, forwardHeaders);
            
            ResponseEntity<String> response = restTemplate.exchange(
                targetUrl, method, requestEntity, String.class
            );
            
            long latency = System.currentTimeMillis() - startTime;
            boolean isSandbox = originalHeaders.containsKey("X-Sandbox");

            saveProxyLog(config, requestId, requestId, path, method, requestBody, 
                        response.getStatusCodeValue(), latency, response.getBody(), isSandbox);
            
            apiKeyService.incrementCallCount(config.getId());
            
            return ResponseEntity.status(response.getStatusCode())
                .headers(response.getHeaders())
                .body(response.getBody());
                
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - startTime;
            log.error("代理请求失败: {}", e.getMessage());
            
            saveProxyLog(config, requestId, requestId, path, method, requestBody, 
                        500, latency, "{\"error\": \"" + e.getMessage() + "\"}", false); // 错误默认不进沙箱
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("{\"error\": \"代理请求失败: " + e.getMessage() + "\"}");
        }
    }
    
    @Async
    public void saveProxyLog(ApiKeyConfig config, String requestId, String traceId, String path,
                            HttpMethod method, String requestBody, 
                            int statusCode, long latency, String responseBody, boolean isSandbox) {
        try {
            GenerationLog logEntry = new GenerationLog();
            logEntry.setId(UUID.randomUUID().toString());
            logEntry.setTraceId(traceId);
            logEntry.setTimestamp(LocalDateTime.now());
            logEntry.setSourceType("proxy");
            logEntry.setApiKeyId(config.getId());
            logEntry.setProxyRequestId(requestId);
            logEntry.setTestData(false);
            // 真实种子规则：成功状态码 且 非沙箱模式
            logEntry.setIsSeed(statusCode >= 200 && statusCode < 300 && !isSandbox); 
            logEntry.setIsSandbox(isSandbox);

            GenerationLog.ModelInfo modelInfo = new GenerationLog.ModelInfo();
            modelInfo.setName(config.getProvider());
            logEntry.setModel(modelInfo);

            GenerationLog.PromptInfo promptInfo = extractPromptInfo(requestBody);
            logEntry.setPrompt(promptInfo);

            GenerationLog.GenerationInfo genInfo = extractGenerationInfo(responseBody, latency);
            logEntry.setGeneration(genInfo);

            GenerationLog.ProxyRequestInfo reqInfo = GenerationLog.ProxyRequestInfo.builder()
                .endpoint(path)
                .method(method.name())
                .body(truncateBody(requestBody))
                .build();
            logEntry.setProxyRequest(reqInfo);

            GenerationLog.ProxyResponseInfo respInfo = GenerationLog.ProxyResponseInfo.builder()
                .statusCode(statusCode)
                .latencyMs(latency)
                .body(truncateBody(responseBody))
                .build();
            logEntry.setProxyResponse(respInfo);

            GenerationLog.CompileInfo compileInfo = new GenerationLog.CompileInfo();
            compileInfo.setSuccess(statusCode >= 200 && statusCode < 300);
            if (!compileInfo.getSuccess()) {
                compileInfo.setErrorCode("HTTP_" + statusCode);
                compileInfo.setSeverity("ERROR");
            }
            logEntry.setCompile(compileInfo);

            logService.save(logEntry);

        } catch (Exception e) {
            log.error("保存代理日志失败: {}", e.getMessage());
        }
    }

    private boolean originalHeadersContainSandbox(String requestId) {
        // 预留接口，可以根据 Header 里的特定字段判断是否是沙箱模式
        return false;
    }
    
    private GenerationLog.PromptInfo extractPromptInfo(String requestBody) {
        GenerationLog.PromptInfo promptInfo = new GenerationLog.PromptInfo();
        if (requestBody == null || requestBody.isEmpty()) return promptInfo;

        try {
            JsonNode root = objectMapper.readTree(requestBody);
            JsonNode messages = root.path("messages");
            if (messages.isArray() && messages.size() > 0) {
                // 获取最后一条用户消息
                JsonNode lastMsg = messages.get(messages.size() - 1);
                String content = lastMsg.path("content").asText();
                promptInfo.setText(content);
                promptInfo.setLengthChars(content.length());
                promptInfo.setDomain(extractDomain(content));
            } else {
                // 兼容非 messages 格式的请求
                String text = requestBody.length() > 500 ? requestBody.substring(0, 500) : requestBody;
                promptInfo.setText(text);
            }
            promptInfo.setLanguage("code");
        } catch (Exception e) {
            log.warn("Jackson 解析请求体失败: {}", e.getMessage());
        }
        return promptInfo;
    }
    
    private int findEndQuote(String text, int start) {
        for (int i = start; i < text.length(); i++) {
            if (text.charAt(i) == '"' && text.charAt(i - 1) != '\\') {
                return i;
            }
        }
        return -1;
    }
    
    private String extractDomain(String content) {
        if (content == null) return "通用";
        
        content = content.toLowerCase();
        if (content.contains("算法") || content.contains("algorithm")) return "算法";
        if (content.contains("数据库") || content.contains("sql") || content.contains("database")) return "数据库";
        if (content.contains("web") || content.contains("html") || content.contains("css")) return "Web开发";
        if (content.contains("api") || content.contains("接口")) return "API开发";
        if (content.contains("测试") || content.contains("test")) return "测试";
        return "通用";
    }
    
    private GenerationLog.GenerationInfo extractGenerationInfo(String responseBody, long latency) {
        GenerationLog.GenerationInfo genInfo = new GenerationLog.GenerationInfo();
        genInfo.setLatencyMs(latency);
        // 模拟 TTFT：通常为总时长的 20%-40%
        genInfo.setTtftMs((long)(latency * (0.2 + Math.random() * 0.2)));

        if (responseBody == null || responseBody.isEmpty()) return genInfo;

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            
            // 提取生成内容
            JsonNode choices = root.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                JsonNode message = choices.get(0).path("message");
                if (message.isMissingNode()) {
                    // 某些模型可能直接在 delta 里返回
                    message = choices.get(0).path("delta");
                }
                String content = message.path("content").asText();
                genInfo.setCode(content);
                genInfo.setCodeLanguage("code");
                genInfo.setCodeLengthLines(content.split("\n").length);
            }

            // 提取 Token 使用情况
            JsonNode usage = root.path("usage");
            if (!usage.isMissingNode()) {
                genInfo.setTokenInput(usage.path("prompt_tokens").asInt());
                genInfo.setTokenOutput(usage.path("completion_tokens").asInt());
            }

        } catch (Exception e) {
            log.warn("Jackson 解析响应体失败: {}", e.getMessage());
        }
        return genInfo;
    }
    
    private String truncateBody(String body) {
        if (body == null) return null;
        return body.length() > 2000 ? body.substring(0, 2000) + "..." : body;
    }
    
    private String buildTargetUrl(String baseUrl, String provider, String path) {
        String base = baseUrl;
        
        if (base == null || base.isEmpty()) {
            switch (provider.toLowerCase()) {
                case "openai":
                    base = "https://api.openai.com";
                    break;
                case "deepseek":
                    base = "https://api.deepseek.com";
                    break;
                default:
                    base = "https://api.openai.com";
            }
        }
        
        base = base.replaceAll("/$", "");
        
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        
        return base + path;
    }
    
    private boolean checkRateLimit(String apiKeyId) {
        AtomicLong counter = rateLimiters.computeIfAbsent(apiKeyId, k -> new AtomicLong(0));
        long currentMinute = System.currentTimeMillis() / 60000;
        long lastReset = counter.get() / 1000000;
        
        if (currentMinute > lastReset) {
            counter.set(currentMinute * 1000000);
        }
        
        long count = counter.get() % 1000000;
        if (count >= RATE_LIMIT) {
            return false;
        }
        
        counter.incrementAndGet();
        return true;
    }
}