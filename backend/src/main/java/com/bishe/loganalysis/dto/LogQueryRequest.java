package com.bishe.loganalysis.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogQueryRequest {
    private String keyword;
    private String domain;
    private Integer complexity;
    private String errorType;
    private Boolean compileSuccess;
    private String qualityLabel;
    private String sourceType;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private Integer page;
    private Integer size;
    private String sortBy;
    private String sortOrder;
}
