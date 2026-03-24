package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.entity.InvitationCode;
import com.bishe.loganalysis.entity.User;
import com.bishe.loganalysis.service.InvitationCodeService;
import com.bishe.loganalysis.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@RestController
@RequestMapping("/invitation")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class InvitationCodeController {
    
    private final InvitationCodeService invitationCodeService;
    private final UserService userService;
    
    // 验证邀请码（公开接口）
    @PostMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateCode(@RequestBody Map<String, String> request) {
        String code = request.get("code");
        boolean valid = invitationCodeService.validateCode(code);
        return ResponseEntity.ok(Map.of(
            "valid", valid,
            "message", valid ? "邀请码有效" : "邀请码无效或已过期"
        ));
    }
    
    // 生成邀请码（仅管理员）
    @PostMapping("/generate")
    public ResponseEntity<Map<String, Object>> generateCode(
            @RequestBody Map<String, Object> request,
            @RequestHeader(value = "X-Username", required = false) String username) {
        try {
            // 验证权限
            if (!isAdmin(username)) {
                return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "权限不足，需要管理员权限"
                ));
            }
            
            String createdBy = (String) request.get("createdBy");
            Integer maxUses = request.get("maxUses") != null ? (Integer) request.get("maxUses") : 1;
            Integer expireDays = request.get("expireDays") != null ? (Integer) request.get("expireDays") : 30;
            
            InvitationCode code = invitationCodeService.generateCode(createdBy, maxUses, expireDays);
            return ResponseEntity.ok(Map.of(
                "success", true,
                "code", code.getCode(),
                "message", "邀请码生成成功"
            ));
        } catch (Exception e) {
            log.error("生成邀请码失败", e);
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "生成邀请码失败: " + e.getMessage()
            ));
        }
    }
    
    // 获取所有邀请码（仅管理员）
    @GetMapping("/list")
    public ResponseEntity<?> getAllCodes(@RequestHeader(value = "X-Username", required = false) String username) {
        if (!isAdmin(username)) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "权限不足，需要管理员权限"
            ));
        }
        return ResponseEntity.ok(invitationCodeService.getAllCodes());
    }
    
    // 禁用邀请码（仅管理员）
    @PutMapping("/{id}/disable")
    public ResponseEntity<Map<String, Object>> disableCode(
            @PathVariable String id,
            @RequestHeader(value = "X-Username", required = false) String username) {
        if (!isAdmin(username)) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "权限不足，需要管理员权限"
            ));
        }
        
        try {
            invitationCodeService.disableCode(id);
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "邀请码已禁用"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    // 启用邀请码（仅管理员）
    @PutMapping("/{id}/enable")
    public ResponseEntity<Map<String, Object>> enableCode(
            @PathVariable String id,
            @RequestHeader(value = "X-Username", required = false) String username) {
        if (!isAdmin(username)) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "权限不足，需要管理员权限"
            ));
        }
        
        try {
            invitationCodeService.enableCode(id);
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "邀请码已启用"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    // 删除邀请码（仅管理员）
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteCode(
            @PathVariable String id,
            @RequestHeader(value = "X-Username", required = false) String username) {
        if (!isAdmin(username)) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "权限不足，需要管理员权限"
            ));
        }
        
        try {
            invitationCodeService.deleteCode(id);
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "邀请码已删除"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    // 检查是否为管理员
    private boolean isAdmin(String username) {
        if (username == null || username.isEmpty()) {
            return false;
        }
        Optional<User> user = userService.getByUsername(username);
        return user.isPresent() && "ADMIN".equals(user.get().getRole());
    }
}