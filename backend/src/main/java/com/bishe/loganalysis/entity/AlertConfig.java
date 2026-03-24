package com.bishe.loganalysis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "alert_configs")
public class AlertConfig {
    
    @Id
    private String id;
    
    private String name;
    
    private String metricName;  // success_rate, avg_latency, error_rate
    
    private String operator;  // >, <, >=, <=, =
    
    private Double threshold;
    
    private String notifyEmail;
    
    private Boolean enabled;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime lastTriggered;
}
