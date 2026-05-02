package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.service.AnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/analysis")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AnalysisController {
    
    private final AnalysisService analysisService;
    
    /**
     * 获取特征重要性分析
     */
    @GetMapping("/feature-importance")
    public ResponseEntity<Map<String, Object>> getFeatureImportance() {
        try {
            Map<String, Object> result = analysisService.getFeatureImportance();
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("获取特征重要性失败", e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "message", "获取特征重要性失败: " + e.getMessage()
            ));
        }
    }
    
    /**
     * 获取异常检测结果
     */
    @GetMapping("/anomalies")
    public ResponseEntity<Map<String, Object>> getAnomalies() {
        try {
            Map<String, Object> result = analysisService.getAnomalies();
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("获取异常检测结果失败", e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "message", "获取异常检测结果失败: " + e.getMessage()
            ));
        }
    }
    
    /**
     * 预测成功率
     */
    @PostMapping("/predict")
    public ResponseEntity<Map<String, Object>> predict(@RequestBody Map<String, Object> request) {
        try {
            Map<String, Object> result = analysisService.predict(request);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("预测失败", e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "message", "预测失败: " + e.getMessage()
            ));
        }
    }

    /**
     * 智能提示词优化
     */
    @PostMapping("/optimize-prompt")
    public ResponseEntity<Map<String, Object>> optimizePrompt(@RequestBody Map<String, String> request) {
        try {
            String prompt = request.get("prompt");
            String context = request.get("context");
            Map<String, Object> result = analysisService.optimizePrompt(prompt, context);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("提示词优化失败", e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "message", "提示词优化失败: " + e.getMessage()
            ));
        }
    }

    /**
     * 真实 API 日志生成 (需要管理员权限)
     */
    @PostMapping("/generate-real")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> generateRealLogs(@RequestBody Map<String, Object> request) {
        try {
            Map<String, Object> result = analysisService.generateRealLogs(request);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("真实日志生成失败", e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "message", "真实日志生成失败: " + e.getMessage()
            ));
        }
    }
}