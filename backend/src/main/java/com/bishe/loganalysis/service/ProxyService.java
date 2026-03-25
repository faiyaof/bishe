package com.bishe.loganalysis.service;

import com.bishe.loganalysis.entity.ApiKeyConfig;
import com.bishe.loganalysis.entity.GenerationLog;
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
            
            HttpEntity<String> requestEntity = new HttpEntity<>(requestBody, forwardHeaders);
            
            ResponseEntity<String> response = restTemplate.exchange(
                targetUrl, method, requestEntity, String.class
            );
            
            long latency = System.currentTimeMillis() - startTime;
            
            saveProxyLog(config, requestId, path, method, requestBody, 
                        response.getStatusCodeValue(), latency, response.getBody());
            
            apiKeyService.incrementCallCount(config.getId());
            
            return ResponseEntity.status(response.getStatusCode())
                .headers(response.getHeaders())
                .body(response.getBody());
                
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - startTime;
            log.error("代理请求失败: {}", e.getMessage());
            
            saveProxyLog(config, requestId, path, method, requestBody, 
                        500, latency, "{\"error\": \"" + e.getMessage() + "\"}");
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("{\"error\": \"代理请求失败: " + e.getMessage() + "\"}");
        }
    }
    
    @Async
    public void saveProxyLog(ApiKeyConfig config, String requestId, String path, 
                            HttpMethod method, String requestBody, 
                            int statusCode, long latency, String responseBody) {
        try {
            GenerationLog log = new GenerationLog();
            log.setId(UUID.randomUUID().toString());
            log.setTimestamp(LocalDateTime.now());
            log.setSourceType("proxy");
            log.setApiKeyId(config.getId());
            log.setProxyRequestId(requestId);
            log.setTestData(false);
            
            GenerationLog.ModelInfo modelInfo = new GenerationLog.ModelInfo();
            modelInfo.setName(config.getProvider());
            log.setModel(modelInfo);
            
            GenerationLog.PromptInfo promptInfo = extractPromptInfo(requestBody);
            log.setPrompt(promptInfo);
            
            GenerationLog.GenerationInfo genInfo = extractGenerationInfo(responseBody, latency);
            log.setGeneration(genInfo);
            
            GenerationLog.ProxyRequestInfo reqInfo = GenerationLog.ProxyRequestInfo.builder()
                .endpoint(path)
                .method(method.name())
                .body(truncateBody(requestBody))
                .build();
            log.setProxyRequest(reqInfo);
            
            GenerationLog.ProxyResponseInfo respInfo = GenerationLog.ProxyResponseInfo.builder()
                .statusCode(statusCode)
                .latencyMs(latency)
                .body(truncateBody(responseBody))
                .build();
            log.setProxyResponse(respInfo);
            
            GenerationLog.CompileInfo compileInfo = new GenerationLog.CompileInfo();
            compileInfo.setSuccess(statusCode >= 200 && statusCode < 300);
            log.setCompile(compileInfo);
            
            logService.save(log);
            
        } catch (Exception e) {
            log.error("保存代理日志失败: {}", e.getMessage());
        }
    }
    
    private GenerationLog.PromptInfo extractPromptInfo(String requestBody) {
        GenerationLog.PromptInfo promptInfo = new GenerationLog.PromptInfo();
        
        if (requestBody == null) return promptInfo;
        
        try {
            String content = extractUserMessage(requestBody);
            promptInfo.setText(content);
            promptInfo.setLengthChars(content != null ? content.length() : 0);
            promptInfo.setLanguage("code");
            promptInfo.setDomain(extractDomain(content));
        } catch (Exception e) {
            log.warn("解析请求体失败: {}", e.getMessage());
        }
        
        return promptInfo;
    }
    
    private String extractUserMessage(String requestBody) {
        if (requestBody == null) return "";
        
        int messagesIdx = requestBody.indexOf("\"messages\"");
        if (messagesIdx == -1) return requestBody.substring(0, Math.min(500, requestBody.length()));
        
        int contentIdx = requestBody.indexOf("\"content\"", messagesIdx);
        if (contentIdx == -1) return "";
        
        int startQuote = requestBody.indexOf("\"", contentIdx + 10);
        if (startQuote == -1) return "";
        
        int endQuote = findEndQuote(requestBody, startQuote + 1);
        if (endQuote == -1) return "";
        
        return requestBody.substring(startQuote + 1, endQuote);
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
        
        if (responseBody == null) return genInfo;
        
        try {
            String code = extractCodeFromResponse(responseBody);
            genInfo.setCode(code);
            genInfo.setCodeLanguage("code");
            genInfo.setCodeLengthLines(code != null ? code.split("\n").length : 0);
            
            genInfo.setTokenInput(extractTokenCount(responseBody, "prompt_tokens"));
            genInfo.setTokenOutput(extractTokenCount(responseBody, "completion_tokens"));
        } catch (Exception e) {
            log.warn("解析响应体失败: {}", e.getMessage());
        }
        
        return genInfo;
    }
    
    private String extractCodeFromResponse(String responseBody) {
        int choicesIdx = responseBody.indexOf("\"choices\"");
        if (choicesIdx == -1) return responseBody.substring(0, Math.min(1000, responseBody.length()));
        
        int contentIdx = responseBody.indexOf("\"content\"", choicesIdx);
        if (contentIdx == -1) return "";
        
        int startQuote = responseBody.indexOf("\"", contentIdx + 10);
        if (startQuote == -1) return "";
        
        int endQuote = findEndQuote(responseBody, startQuote + 1);
        if (endQuote == -1) return "";
        
        return responseBody.substring(startQuote + 1, endQuote);
    }
    
    private Integer extractTokenCount(String responseBody, String tokenType) {
        int idx = responseBody.indexOf("\"" + tokenType + "\"");
        if (idx == -1) return null;
        
        int colonIdx = responseBody.indexOf(":", idx);
        if (colonIdx == -1) return null;
        
        int start = colonIdx + 1;
        while (start < responseBody.length() && responseBody.charAt(start) == ' ') start++;
        
        int end = start;
        while (end < responseBody.length() && Character.isDigit(responseBody.charAt(end))) end++;
        
        if (end > start) {
            return Integer.parseInt(responseBody.substring(start, end));
        }
        return null;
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