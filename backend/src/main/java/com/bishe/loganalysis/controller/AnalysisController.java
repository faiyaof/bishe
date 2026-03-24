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
}