package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.service.ProxyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

@Slf4j
@RestController
@RequestMapping("/proxy/v1")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ProxyForwardController {
    
    private final ProxyService proxyService;
    
    @RequestMapping(value = "/chat/completions", method = {RequestMethod.POST})
    public ResponseEntity<String> chatCompletions(
            @RequestBody(required = false) String body,
            @RequestHeader HttpHeaders headers,
            HttpServletRequest request) {
        
        String proxyKey = extractProxyKey(headers);
        if (proxyKey == null) {
            return ResponseEntity.status(401)
                .body("{\"error\": \"请提供有效的代理Key，格式: Bearer proxy_xxx\"}");
        }
        
        log.info("代理请求: /v1/chat/completions, Key: {}", maskKey(proxyKey));
        return proxyService.forwardRequest(proxyKey, "/v1/chat/completions", HttpMethod.POST, body, headers);
    }
    
    @RequestMapping(value = "/completions", method = {RequestMethod.POST})
    public ResponseEntity<String> completions(
            @RequestBody(required = false) String body,
            @RequestHeader HttpHeaders headers) {
        
        String proxyKey = extractProxyKey(headers);
        if (proxyKey == null) {
            return ResponseEntity.status(401)
                .body("{\"error\": \"请提供有效的代理Key，格式: Bearer proxy_xxx\"}");
        }
        
        return proxyService.forwardRequest(proxyKey, "/v1/completions", HttpMethod.POST, body, headers);
    }
    
    @GetMapping("/models")
    public ResponseEntity<String> listModels(@RequestHeader HttpHeaders headers) {
        String proxyKey = extractProxyKey(headers);
        if (proxyKey == null) {
            return ResponseEntity.status(401)
                .body("{\"error\": \"请提供有效的代理Key，格式: Bearer proxy_xxx\"}");
        }
        
        return proxyService.forwardRequest(proxyKey, "/v1/models", HttpMethod.GET, null, headers);
    }
    
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("{\"status\": \"ok\", \"service\": \"proxy\"}");
    }
    
    private String extractProxyKey(HttpHeaders headers) {
        String authHeader = headers.getFirst("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String key = authHeader.substring(7);
            if (key.startsWith("proxy_")) {
                return key;
            }
        }
        return null;
    }
    
    private String maskKey(String key) {
        if (key == null || key.length() < 12) return "****";
        return key.substring(0, 8) + "****" + key.substring(key.length() - 4);
    }
}