package com.bishe.loganalysis.repository;

import com.bishe.loganalysis.entity.GenerationLog;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface GenerationLogRepository extends MongoRepository<GenerationLog, String> {
    
    List<GenerationLog> findByPromptDomain(String domain);
    
    List<GenerationLog> findByCompileSuccess(Boolean success);
    
    @Query("{'timestamp': {$gte: ?0, $lte: ?1}}")
    List<GenerationLog> findByDateRange(LocalDateTime start, LocalDateTime end);
    
    @Query("{'prompt.domain': ?0, 'prompt.complexity': ?1, 'compile.success': false}")
    List<GenerationLog> findFailedLogsByDomainAndComplexity(String domain, Integer complexity);
    
    long countByCompileSuccess(Boolean success);
    
    long countByPromptDomain(String domain);

    long countByIsSeed(Boolean isSeed);
    
    long countBySourceType(String sourceType);
}
