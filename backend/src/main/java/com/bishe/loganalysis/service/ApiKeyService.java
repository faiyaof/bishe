package com.bishe.loganalysis.service;

import com.bishe.loganalysis.entity.ApiKeyConfig;
import com.bishe.loganalysis.repository.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyService {
    
    private final ApiKeyRepository apiKeyRepository;
    
    @Value("${app.encryption.secret:DefaultSecretKey1234567890123456}")
    private String encryptionSecret;
    
    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/ECB/PKCS5Padding";
    
    public ApiKeyConfig createApiKey(String userId, String name, String provider, String rawKey, String baseUrl) {
        String encryptedKey = encrypt(rawKey);
        String proxyKey = generateProxyKey(provider);
        
        ApiKeyConfig config = ApiKeyConfig.builder()
            .userId(userId)
            .name(name)
            .provider(provider)
            .encryptedKey(encryptedKey)
            .proxyKey(proxyKey)
            .baseUrl(baseUrl)
            .enabled(true)
            .callCount(0L)
            .createdAt(LocalDateTime.now())
            .build();
        
        return apiKeyRepository.save(config);
    }
    
    public List<ApiKeyConfig> getUserApiKeys(String userId) {
        return apiKeyRepository.findByUserId(userId);
    }
    
    public Optional<ApiKeyConfig> getByProxyKey(String proxyKey) {
        return apiKeyRepository.findByProxyKey(proxyKey);
    }
    
    public ApiKeyConfig updateApiKey(String id, String userId, String name, String baseUrl, Boolean enabled) {
        ApiKeyConfig config = apiKeyRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("API Key不存在"));
        
        if (!config.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此API Key");
        }
        
        if (name != null) config.setName(name);
        if (baseUrl != null) config.setBaseUrl(baseUrl);
        if (enabled != null) config.setEnabled(enabled);
        
        return apiKeyRepository.save(config);
    }
    
    public void deleteApiKey(String id, String userId) {
        ApiKeyConfig config = apiKeyRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("API Key不存在"));
        
        if (!config.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此API Key");
        }
        
        apiKeyRepository.deleteById(id);
    }
    
    public ApiKeyConfig toggleApiKey(String id, String userId) {
        ApiKeyConfig config = apiKeyRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("API Key不存在"));
        
        if (!config.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此API Key");
        }
        
        config.setEnabled(!config.getEnabled());
        return apiKeyRepository.save(config);
    }
    
    public void incrementCallCount(String apiKeyId) {
        apiKeyRepository.findById(apiKeyId).ifPresent(config -> {
            config.setCallCount(config.getCallCount() + 1);
            config.setLastUsedAt(LocalDateTime.now());
            apiKeyRepository.save(config);
        });
    }
    
    public String decryptKey(String encryptedKey) {
        return decrypt(encryptedKey);
    }
    
    public String getMaskedKey(String proxyKey) {
        if (proxyKey == null || proxyKey.length() < 12) {
            return "****";
        }
        return proxyKey.substring(0, 8) + "****" + proxyKey.substring(proxyKey.length() - 4);
    }
    
    private String generateProxyKey(String provider) {
        String randomPart = UUID.randomUUID().toString().replace("-", "");
        return "proxy_" + provider.toLowerCase() + "_" + randomPart;
    }
    
    private String encrypt(String plainText) {
        try {
            SecretKeySpec keySpec = new SecretKeySpec(getKeyBytes(), ALGORITHM);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec);
            byte[] encrypted = cipher.doFinal(plainText.getBytes("UTF-8"));
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new RuntimeException("加密失败", e);
        }
    }
    
    private String decrypt(String encryptedText) {
        try {
            SecretKeySpec keySpec = new SecretKeySpec(getKeyBytes(), ALGORITHM);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec);
            byte[] decoded = Base64.getDecoder().decode(encryptedText);
            byte[] decrypted = cipher.doFinal(decoded);
            return new String(decrypted, "UTF-8");
        } catch (Exception e) {
            throw new RuntimeException("解密失败", e);
        }
    }
    
    private byte[] getKeyBytes() {
        byte[] key = new byte[16];
        byte[] secretBytes = encryptionSecret.getBytes();
        System.arraycopy(secretBytes, 0, key, 0, Math.min(secretBytes.length, 16));
        return key;
    }
}