package com.bishe.loganalysis.service;

import com.bishe.loganalysis.entity.GenerationLog;
import com.bishe.loganalysis.repository.GenerationLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 异步日志写入器
 * 用于在后台异步保存内部 AI 生成日志，不阻塞主业务流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogAsyncWriter {

    private final GenerationLogRepository logRepository;

    /**
     * 异步保存内部生成日志
     * 使用自定义线程池 "logExecutor"
     */
    @Async("logExecutor")
    public void saveInternalLog(String promptText, String content, long latencyMs, 
                                int promptTokens, int completionTokens, boolean apiSuccess, String error) {
        try {
            GenerationLog logEntry = new GenerationLog();
            logEntry.setId(UUID.randomUUID().toString());
            logEntry.setTraceId(UUID.randomUUID().toString());
            logEntry.setTimestamp(LocalDateTime.now());
            logEntry.setSourceType("internal");
            logEntry.setIsSeed(false);
            logEntry.setTestData(false);

            // 动态评估清晰度和复杂度 (避免硬编码)
            double clarity = calculateHeuristicClarity(promptText);
            int complexity = calculateHeuristicComplexity(promptText);

            // 判别实际业务成败 (API成功不代表生成成功)
            boolean actualSuccess = apiSuccess && isResponseValid(content);
            String finalError = error;
            if (apiSuccess && !actualSuccess) {
                finalError = "用户请求过于模糊，AI拒绝生成或未提供有效代码内容";
            }

            logEntry.setModel(GenerationLog.ModelInfo.builder()
                .name("deepseek-chat")
                .version("v1")
                .build());

            logEntry.setPrompt(GenerationLog.PromptInfo.builder()
                .text(promptText)
                .lengthChars(promptText.length())
                .domain("System-Internal")
                .complexity(complexity)
                .clarityScore(clarity)
                .build());

            logEntry.setGeneration(GenerationLog.GenerationInfo.builder()
                .latencyMs(latencyMs)
                .tokenInput(promptTokens)
                .tokenOutput(completionTokens)
                .code(content)
                .codeLengthLines(content != null ? content.split("\n").length : 0)
                .build());

            logEntry.setCompile(GenerationLog.CompileInfo.builder()
                .success(actualSuccess)
                .errorMessage(finalError)
                .errorType(actualSuccess ? null : (apiSuccess ? "VagueRequestRefusal" : "InternalApiError"))
                .build());

            logRepository.save(logEntry);
            log.debug("内部日志分析入库: {} (Clarity: {}, Success: {})", logEntry.getId(), clarity, actualSuccess);

        } catch (Exception e) {
            log.error("异步记录内部日志失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 启发式计算清晰度 (基于文本长度和结构)
     */
    private double calculateHeuristicClarity(String text) {
        if (text == null || text.trim().isEmpty()) return 0.0;
        int len = text.length();
        if (len < 10) return 0.2; // 极短
        if (len < 30) return 0.5; // 短小
        if (text.contains("背景信息") && text.contains("用户问题")) return 0.9; // 结构化
        return Math.min(1.0, 0.6 + (len / 200.0));
    }

    /**
     * 启发式计算复杂度 (基于关键词识别)
     */
    private int calculateHeuristicComplexity(String text) {
        if (text == null) return 1;
        int base = 2;
        if (text.contains("算法") || text.contains("排序")) base += 2;
        if (text.contains("前端") || text.contains("UI")) base += 1;
        if (text.contains("优化") || text.contains("高级")) base += 1;
        return Math.min(5, base);
    }

    /**
     * 检测 AI 回复是否包含有效内容 (排除拒绝话术)
     */
    private boolean isResponseValid(String content) {
        if (content == null || content.length() < 10) return false;
        // 如果包含这些明显的拒绝词，判定为业务失败
        String lower = content.toLowerCase();
        if (lower.contains("太过模糊") || lower.contains("无法生成") || lower.contains("缺少具体的") 
            || lower.contains("无法识别") || lower.contains("对不起，我无法")) {
            return false;
        }
        // 如果是代码生成类的内部任务，但返回内容没有包含代码块标识符，也判定为低质量/失败
        return content.contains("```") || content.contains("{") || content.length() > 50;
    }
}
