package com.bishe.loganalysis.repository;

import com.bishe.loganalysis.entity.ApiKeyConfig;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApiKeyRepository extends MongoRepository<ApiKeyConfig, String> {
    
    List<ApiKeyConfig> findByUserId(String userId);
    
    Optional<ApiKeyConfig> findByProxyKey(String proxyKey);
    
    boolean existsByProxyKey(String proxyKey);
    
    long countByUserId(String userId);
}