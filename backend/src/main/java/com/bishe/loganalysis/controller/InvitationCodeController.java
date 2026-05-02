package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.entity.InvitationCode;
import com.bishe.loganalysis.service.InvitationCodeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/invitation")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class InvitationCodeController {

    private final InvitationCodeService invitationCodeService;

    @PostMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateCode(@RequestBody Map<String, String> request) {
        String code = request.get("code");
        boolean valid = invitationCodeService.validateCode(code);
        return ResponseEntity.ok(Map.of(
            "valid", valid,
            "message", valid ? "邀请码有效" : "邀请码无效或已过期"
        ));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/generate")
    public ResponseEntity<Map<String, Object>> generateCode(@RequestBody Map<String, Object> request) {
        try {
            String createdBy = currentUsername();
            int maxUses = request.get("maxUses") instanceof Number
                ? ((Number) request.get("maxUses")).intValue()
                : 1;
            int expireDays = request.get("expireDays") instanceof Number
                ? ((Number) request.get("expireDays")).intValue()
                : 30;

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

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/list")
    public ResponseEntity<?> getAllCodes() {
        return ResponseEntity.ok(invitationCodeService.getAllCodes());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/disable")
    public ResponseEntity<Map<String, Object>> disableCode(@PathVariable String id) {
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

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/enable")
    public ResponseEntity<Map<String, Object>> enableCode(@PathVariable String id) {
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

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteCode(@PathVariable String id) {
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

    private String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null) {
            return "";
        }
        return authentication.getName();
    }
}
