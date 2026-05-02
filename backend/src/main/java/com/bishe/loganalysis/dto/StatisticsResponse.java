package com.bishe.loganalysis.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatisticsResponse {
    private Long totalLogs;
    private Long successCount;
    private Double successRate;
    private Double avgLatency;
    private Double avgTokenOutput;
    private Long seedCount;
    private Long apiCount;
    private Long simCount;
    private String topErrorType;
}
