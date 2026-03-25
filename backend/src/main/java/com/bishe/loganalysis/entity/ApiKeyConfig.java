package com.bishe.loganalysis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "api_keys")
public class ApiKeyConfig {
    
    @Id
    private String id;
    
    @Indexed
    private String userId;
    
    private String name;
    
    private String provider;
    
    private String encryptedKey;
    
    @Indexed(unique = true)
    private String proxyKey;
    
    private String baseUrl;
    
    @Builder.Default
    private Boolean enabled = true;
    
    @Builder.Default
    private Long callCount = 0L;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime lastUsedAt;
}