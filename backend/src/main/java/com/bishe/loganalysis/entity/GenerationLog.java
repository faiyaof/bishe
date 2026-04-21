package com.bishe.loganalysis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "logs")
@CompoundIndex(def = "{'prompt.domain': 1, 'prompt.complexity': 1, 'compile.success': 1}")
public class GenerationLog {
    
    @Id
    private String id;

    @Indexed
    private String traceId;

    private Boolean isSeed;

    private Boolean isSandbox;
    
    @Indexed
    private LocalDateTime timestamp;
    
    private ModelInfo model;
    
    private PromptInfo prompt;
    
    private GenerationInfo generation;
    
    private CompileInfo compile;
    
    private ExecuteTestInfo executeTest;
    
    private EnvironmentInfo environment;
    
    private MetaInfo meta;
    
    private LabelsInfo labels;
    
    private Boolean testData;
    
    @Indexed
    private String apiKeyId;
    
    private String proxyRequestId;
    
    @Indexed
    private String sourceType;
    
    private ProxyRequestInfo proxyRequest;
    
    private ProxyResponseInfo proxyResponse;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModelInfo {
        private String name;
        private String version;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PromptInfo {
        private String text;
        private String language;
        
        @Indexed
        private String domain;
        
        @Indexed
        private Integer complexity;
        
        private Double clarityScore;
        private Integer lengthChars;
        private List<String> constraints;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GenerationInfo {
        private String code;
        private String codeLanguage;
        private Integer codeLengthLines;
        private Integer tokenInput;
        private Integer tokenOutput;
        private Long latencyMs;
        private Long ttftMs;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompileInfo {
        private Boolean success;
        private String errorType;
        private String errorMessage;
        private String errorCode;
        private String severity;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExecuteTestInfo {
        private Boolean ran;
        private Double passRate;
        private Integer failedCases;
        private Boolean timeout;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EnvironmentInfo {
        private String pythonVersion;
        private List<String> dependencies;
        private ResourceInfo resource;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResourceInfo {
        private Integer cpuCores;
        private Double memGb;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MetaInfo {
        private Long seed;
        private String generatorVersion;
        private String scenario;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LabelsInfo {
        private String qualityLabel;
        private String difficultyBucket;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProxyRequestInfo {
        private String endpoint;
        private String method;
        private Map<String, String> headers;
        private String body;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProxyResponseInfo {
        private Integer statusCode;
        private Long latencyMs;
        private String body;
    }
}
