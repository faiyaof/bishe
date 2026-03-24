package com.bishe.loganalysis.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisResponse {
    private Map<String, Object> featureImportance;
    private List<String> insights;
    private Map<String, Object> recommendations;
    private Double modelAccuracy;
}
