package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.dto.LogQueryRequest;
import com.bishe.loganalysis.dto.StatisticsResponse;
import com.bishe.loganalysis.entity.GenerationLog;
import com.bishe.loganalysis.service.LogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/logs")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class LogController {
    
    private final LogService logService;
    
    // 分页查询日志
    @PostMapping("/query")
    public ResponseEntity<Page<GenerationLog>> queryLogs(@RequestBody LogQueryRequest request) {
        return ResponseEntity.ok(logService.queryLogs(request));
    }
    
    // 获取总体统计
    @GetMapping("/statistics/overall")
    public ResponseEntity<StatisticsResponse> getOverallStatistics() {
        return ResponseEntity.ok(logService.getOverallStatistics());
    }
    
    // 按领域统计成功率
    @GetMapping("/statistics/domain")
    public ResponseEntity<List<Document>> getSuccessRateByDomain() {
        return ResponseEntity.ok(logService.getSuccessRateByDomain());
    }
    
    // 按复杂度统计
    @GetMapping("/statistics/complexity")
    public ResponseEntity<List<Document>> getStatsByComplexity() {
        return ResponseEntity.ok(logService.getStatsByComplexity());
    }
    
    // 高频错误统计
    @GetMapping("/statistics/errors")
    public ResponseEntity<List<Document>> getErrorDistribution() {
        return ResponseEntity.ok(logService.getErrorDistribution());
    }
    
    // 清晰度与成功率关系
    @GetMapping("/statistics/clarity")
    public ResponseEntity<List<Document>> getClarityVsSuccess() {
        return ResponseEntity.ok(logService.getClarityVsSuccess());
    }
    
    // Token消耗分布
    @GetMapping("/statistics/token")
    public ResponseEntity<List<Document>> getTokenDistribution() {
        return ResponseEntity.ok(logService.getTokenDistribution());
    }
    
    // 代码长度与失败率分析
    @GetMapping("/statistics/codelength")
    public ResponseEntity<List<Document>> getCodeLengthVsFailure() {
        return ResponseEntity.ok(logService.getCodeLengthVsFailure());
    }
    
    // 耗时分布分析
    @GetMapping("/statistics/latency")
    public ResponseEntity<List<Document>> getLatencyDistribution() {
        return ResponseEntity.ok(logService.getLatencyDistribution());
    }
    
    // 领域-复杂度矩阵
    @GetMapping("/statistics/matrix")
    public ResponseEntity<List<Document>> getDomainComplexityMatrix() {
        return ResponseEntity.ok(logService.getDomainComplexityMatrix());
    }
    
    // 时间序列分析
    @GetMapping("/statistics/timeseries")
    public ResponseEntity<List<Document>> getTimeSeries(
            @RequestParam(defaultValue = "day") String interval) {
        return ResponseEntity.ok(logService.getTimeSeries(interval));
    }
    
    // 按数据来源统计
    @GetMapping("/statistics/source")
    public ResponseEntity<List<Document>> getStatsBySourceType() {
        return ResponseEntity.ok(logService.getStatsBySourceType());
    }
    
    // 获取异常日志
    @GetMapping("/anomalies")
    public ResponseEntity<List<Document>> getAnomalyLogs() {
        return ResponseEntity.ok(logService.getAnomalyLogs());
    }
    
    // 获取系统监控指标
    @GetMapping("/metrics")
    public ResponseEntity<Document> getSystemMetrics() {
        return ResponseEntity.ok(logService.getSystemMetrics());
    }
    
    // 批量导入日志
    @PostMapping("/import")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> importLogs(
            @RequestBody List<GenerationLog> logs) {
        int count = logService.batchSave(logs);
        return ResponseEntity.ok(Map.of("imported", count));
    }
    
    // 从 HuggingFace 导入
    @PostMapping("/import-hf")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> importHuggingFace(
            @RequestBody Map<String, Object> request) {
        return ResponseEntity.ok(logService.importHfDataset(request));
    }
    
    // 查看导入状态
    @GetMapping("/import-status")
    public ResponseEntity<Map<String, Object>> getImportStatus() {
        return ResponseEntity.ok(logService.getImportStatus());
    }
    
    // 上传文件导入
    @PostMapping("/import-file")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> importFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "instruction") String inputField,
            @RequestParam(defaultValue = "output") String outputField,
            @RequestParam(defaultValue = "Uploaded-Model") String modelName,
            @RequestParam(defaultValue = "false") boolean clearOld,
            @RequestParam(defaultValue = "10000") int limit) {
        return ResponseEntity.ok(logService.importFile(file, inputField, outputField, modelName, clearOld, limit));
    }
    
    // 删除日志
    @DeleteMapping("/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> deleteLogs(@RequestBody List<String> ids) {
        long count = logService.deleteLogs(ids);
        return ResponseEntity.ok(Map.of("deleted", count));
    }
    
    // 清空所有日志
    @DeleteMapping("/clear")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> clearAllLogs() {
        long count = logService.deleteAllLogs();
        return ResponseEntity.ok(Map.of("deleted", count));
    }
    
    // 导出CSV
    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv(@RequestBody(required = false) LogQueryRequest request) {
        // TODO: 实现CSV导出
        return ResponseEntity.ok(new byte[0]);
    }

    // 标记为种子数据
    @PostMapping("/{id}/mark-seed")
    public ResponseEntity<Map<String, Object>> markAsSeed(
            @PathVariable String id,
            @RequestParam boolean isSeed) {
        logService.markAsSeed(id, isSeed);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // 清空种子标记
    @DeleteMapping("/seeds/clear")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> clearSeeds() {
        logService.clearSeeds();
        return ResponseEntity.ok(Map.of("success", true));
    }
}
