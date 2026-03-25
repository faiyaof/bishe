package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.entity.ApiKeyConfig;
import com.bishe.loganalysis.entity.User;
import com.bishe.loganalysis.service.ApiKeyService;
import com.bishe.loganalysis.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/proxy")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ProxyController {
    
    private final ApiKeyService apiKeyService;
    private final UserService userService;
    
    private String getCurrentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new RuntimeException("用户未认证");
        }
        return authentication.getName();
    }
    
    @PostMapping("/keys")
    public ResponseEntity<Map<String, Object>> createApiKey(@RequestBody Map<String, String> request) {
        try {
            String userId = getUserId(getCurrentUsername());
            
            String name = request.get("name");
            String provider = request.get("provider");
            String rawKey = request.get("apiKey");
            String baseUrl = request.get("baseUrl");
            
            if (name == null || provider == null || rawKey == null) {
                return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "名称、提供商和API Key不能为空"
                ));
            }
            
            ApiKeyConfig config = apiKeyService.createApiKey(userId, name, provider, rawKey, baseUrl);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "API Key创建成功",
                "data", Map.of(
                    "id", config.getId(),
                    "name", config.getName(),
                    "provider", config.getProvider(),
                    "proxyKey", config.getProxyKey(),
                    "maskedKey", apiKeyService.getMaskedKey(config.getProxyKey())
                )
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    @GetMapping("/keys")
    public ResponseEntity<?> getApiKeys() {
        try {
            String userId = getUserId(getCurrentUsername());
            List<ApiKeyConfig> keys = apiKeyService.getUserApiKeys(userId);
            
            List<Map<String, Object>> result = keys.stream().map(config -> {
                Map<String, Object> map = new java.util.HashMap<>();
                map.put("id", config.getId());
                map.put("name", config.getName());
                map.put("provider", config.getProvider());
                map.put("proxyKey", apiKeyService.getMaskedKey(config.getProxyKey()));
                map.put("fullProxyKey", config.getProxyKey());
                map.put("baseUrl", config.getBaseUrl());
                map.put("enabled", config.getEnabled());
                map.put("callCount", config.getCallCount());
                map.put("createdAt", config.getCreatedAt());
                map.put("lastUsedAt", config.getLastUsedAt());
                return map;
            }).collect(Collectors.toList());
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    @PutMapping("/keys/{id}")
    public ResponseEntity<Map<String, Object>> updateApiKey(
            @PathVariable String id,
            @RequestBody Map<String, Object> request) {
        try {
            String userId = getUserId(getCurrentUsername());
            
            String name = (String) request.get("name");
            String baseUrl = (String) request.get("baseUrl");
            Boolean enabled = request.get("enabled") != null ? (Boolean) request.get("enabled") : null;
            
            apiKeyService.updateApiKey(id, userId, name, baseUrl, enabled);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "更新成功"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    @DeleteMapping("/keys/{id}")
    public ResponseEntity<Map<String, Object>> deleteApiKey(@PathVariable String id) {
        try {
            String userId = getUserId(getCurrentUsername());
            apiKeyService.deleteApiKey(id, userId);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "删除成功"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    @PostMapping("/keys/{id}/toggle")
    public ResponseEntity<Map<String, Object>> toggleApiKey(@PathVariable String id) {
        try {
            String userId = getUserId(getCurrentUsername());
            ApiKeyConfig config = apiKeyService.toggleApiKey(id, userId);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", config.getEnabled() ? "已启用" : "已禁用",
                "enabled", config.getEnabled()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    @GetMapping("/stats")
    public ResponseEntity<?> getProxyStats() {
        try {
            String userId = getUserId(getCurrentUsername());
            List<ApiKeyConfig> keys = apiKeyService.getUserApiKeys(userId);
            
            long totalCalls = keys.stream().mapToLong(ApiKeyConfig::getCallCount).sum();
            long activeKeys = keys.stream().filter(k -> k.getEnabled()).count();
            
            return ResponseEntity.ok(Map.of(
                "totalKeys", keys.size(),
                "activeKeys", activeKeys,
                "totalCalls", totalCalls
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    private String getUserId(String username) {
        if (username == null || username.isEmpty()) {
            throw new RuntimeException("请提供用户信息");
        }
        Optional<User> user = userService.getByUsername(username);
        if (user.isEmpty()) {
            throw new RuntimeException("用户不存在");
        }
        return user.get().getId();
    }
}