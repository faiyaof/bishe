package com.bishe.loganalysis.config;

import com.bishe.loganalysis.service.InvitationCodeService;
import com.bishe.loganalysis.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    
    private final InvitationCodeService invitationCodeService;
    private final UserService userService;
    
    @Override
    public void run(String... args) throws Exception {
        // 初始化默认邀请码
        invitationCodeService.initDefaultCode();
        
        // 确保管理员用户存在且角色正确
        try {
            var adminUser = userService.getByUsername("admin");
            if (adminUser.isPresent()) {
                // 如果管理员用户存在但角色不是ADMIN，更新角色
                if (!"ADMIN".equals(adminUser.get().getRole())) {
                    userService.updateRole(adminUser.get().getId(), "ADMIN");
                    log.info("管理员用户角色已更新为ADMIN");
                } else {
                    log.info("管理员用户已存在且角色正确");
                }
            } else {
                // 创建默认管理员用户
                userService.register("admin", "admin@example.com", "admin123", "ADMIN");
                log.info("默认管理员用户创建成功");
            }
        } catch (Exception e) {
            log.error("管理员用户初始化失败", e);
        }
        
        log.info("数据初始化完成");
    }
}