package com.bishe.loganalysis.service;

import com.bishe.loganalysis.entity.InvitationCode;
import com.bishe.loganalysis.repository.InvitationCodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvitationCodeService {
    
    private final InvitationCodeRepository invitationCodeRepository;
    
    // 生成邀请码
    public InvitationCode generateCode(String createdBy, Integer maxUses, Integer expireDays) {
        String code = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        
        InvitationCode invitationCode = InvitationCode.builder()
            .code(code)
            .createdBy(createdBy)
            .maxUses(maxUses != null ? maxUses : 1)
            .usedCount(0)
            .enabled(true)
            .createdAt(LocalDateTime.now())
            .expiresAt(expireDays != null ? LocalDateTime.now().plusDays(expireDays) : null)
            .build();
        
        return invitationCodeRepository.save(invitationCode);
    }
    
    // 验证邀请码
    public boolean validateCode(String code) {
        var codeOpt = invitationCodeRepository.findByCode(code);
        if (codeOpt.isEmpty()) {
            return false;
        }
        
        InvitationCode invitationCode = codeOpt.get();
        
        // 检查是否启用
        if (!invitationCode.getEnabled()) {
            return false;
        }
        
        // 检查是否过期
        if (invitationCode.getExpiresAt() != null && 
            LocalDateTime.now().isAfter(invitationCode.getExpiresAt())) {
            return false;
        }
        
        // 检查使用次数
        if (invitationCode.getUsedCount() >= invitationCode.getMaxUses()) {
            return false;
        }
        
        return true;
    }
    
    // 使用邀请码
    public boolean useCode(String code) {
        var codeOpt = invitationCodeRepository.findByCode(code);
        if (codeOpt.isEmpty()) {
            return false;
        }
        
        InvitationCode invitationCode = codeOpt.get();
        
        if (!validateCode(code)) {
            return false;
        }
        
        invitationCode.setUsedCount(invitationCode.getUsedCount() + 1);
        invitationCodeRepository.save(invitationCode);
        
        return true;
    }
    
    // 获取所有邀请码
    public List<InvitationCode> getAllCodes() {
        return invitationCodeRepository.findAll();
    }
    
    // 禁用邀请码
    public InvitationCode disableCode(String id) {
        var codeOpt = invitationCodeRepository.findById(id);
        if (codeOpt.isEmpty()) {
            throw new RuntimeException("邀请码不存在");
        }
        
        InvitationCode invitationCode = codeOpt.get();
        invitationCode.setEnabled(false);
        return invitationCodeRepository.save(invitationCode);
    }
    
    // 启用邀请码
    public InvitationCode enableCode(String id) {
        var codeOpt = invitationCodeRepository.findById(id);
        if (codeOpt.isEmpty()) {
            throw new RuntimeException("邀请码不存在");
        }
        
        InvitationCode invitationCode = codeOpt.get();
        invitationCode.setEnabled(true);
        return invitationCodeRepository.save(invitationCode);
    }
    
    // 删除邀请码
    public void deleteCode(String id) {
        invitationCodeRepository.deleteById(id);
    }
    
    // 初始化默认邀请码
    public void initDefaultCode() {
        if (!invitationCodeRepository.existsByCode("QWERTY")) {
            InvitationCode defaultCode = InvitationCode.builder()
                .code("QWERTY")
                .createdBy("system")
                .maxUses(999)
                .usedCount(0)
                .enabled(true)
                .createdAt(LocalDateTime.now())
                .expiresAt(null)
                .build();
            invitationCodeRepository.save(defaultCode);
            log.info("初始化默认邀请码: QWERTY");
        }
    }
}