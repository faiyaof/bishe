package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.config.JwtTokenProvider;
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
@RequestMapping("/users")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class UserController {
    
    private final UserService userService;
    private final InvitationCodeService invitationCodeService;
    private final JwtTokenProvider jwtTokenProvider;
    
    // 用户注册
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, String> request) {
        try {
            String role = request.get("role");
            String invitationCode = request.get("invitationCode");
            
            // 如果是管理员注册，需要验证邀请码
            if ("ADMIN".equals(role)) {
                if (invitationCode == null || invitationCode.isEmpty()) {
                    return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "注册管理员需要邀请码"
                    ));
                }
                
                if (!invitationCodeService.validateCode(invitationCode)) {
                    return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "邀请码无效或已过期"
                    ));
                }
            }
            
            User user = userService.register(
                request.get("username"),
                request.get("email"),
                request.get("password"),
                role
            );
            
            // 如果是管理员注册且使用了邀请码，标记邀请码已使用
            if ("ADMIN".equals(role) && invitationCode != null) {
                invitationCodeService.useCode(invitationCode);
            }
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "注册成功",
                "userId", user.getId()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    // 用户登录
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> request) {
        var user = userService.login(request.get("username"), request.get("password"));
        if (user.isPresent()) {
            String token = jwtTokenProvider.generateToken(
                user.get().getUsername(), 
                user.get().getRole()
            );
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "登录成功",
                "token", token,
                "user", Map.of(
                    "id", user.get().getId(),
                    "username", user.get().getUsername(),
                    "role", user.get().getRole()
                )
            ));
        }
        return ResponseEntity.status(401).body(Map.of(
            "success", false,
            "message", "用户名或密码错误"
        ));
    }
    
    // 获取所有用户（需要传递当前用户名进行权限验证）
    @GetMapping("/list")
    public ResponseEntity<?> getAllUsers(@RequestHeader(value = "X-Username", required = false) String username) {
        // 验证当前用户是否为管理员
        if (username == null || username.isEmpty()) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "请提供用户信息"
            ));
        }
        
        Optional<User> currentUser = userService.getByUsername(username);
        if (currentUser.isEmpty() || !"ADMIN".equals(currentUser.get().getRole())) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "权限不足，需要管理员权限"
            ));
        }
        
        return ResponseEntity.ok(userService.getAllUsers());
    }
    
    // 更新用户角色（需要传递当前用户名进行权限验证）
    @PutMapping("/{userId}/role")
    public ResponseEntity<Map<String, Object>> updateRole(
            @PathVariable String userId,
            @RequestBody Map<String, String> request,
            @RequestHeader(value = "X-Username", required = false) String username) {
        try {
            // 验证当前用户是否为管理员
            if (username == null || username.isEmpty()) {
                return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "请提供用户信息"
                ));
            }
            
            Optional<User> currentUser = userService.getByUsername(username);
            if (currentUser.isEmpty() || !"ADMIN".equals(currentUser.get().getRole())) {
                return ResponseEntity.status(403).body(Map.of(
                    "success", false,
                    "message", "权限不足，需要管理员权限"
                ));
            }
            
            User user = userService.updateRole(userId, request.get("role"));
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "角色更新成功"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
    
    // 删除用户（需要传递当前用户名进行权限验证）
    @DeleteMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> deleteUser(
            @PathVariable String userId,
            @RequestHeader(value = "X-Username", required = false) String username) {
        // 验证当前用户是否为管理员
        if (username == null || username.isEmpty()) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "请提供用户信息"
            ));
        }
        
        Optional<User> currentUser = userService.getByUsername(username);
        if (currentUser.isEmpty() || !"ADMIN".equals(currentUser.get().getRole())) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "权限不足，需要管理员权限"
            ));
        }
        
        userService.deleteUser(userId);
        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "用户删除成功"
        ));
    }
    
    // 重置管理员用户（仅用于开发环境）
    @PostMapping("/reset-admin")
    public ResponseEntity<Map<String, Object>> resetAdmin(@RequestBody Map<String, String> request) {
        String secretKey = request.get("secretKey");
        
        // 简单的密钥验证（生产环境应该使用更安全的方式）
        if (!"reset-admin-2024".equals(secretKey)) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "密钥无效"
            ));
        }
        
        try {
            // 检查管理员用户是否存在
            Optional<User> adminUser = userService.getByUsername("admin");
            
            if (adminUser.isPresent()) {
                // 更新管理员密码和角色
                User user = adminUser.get();
                user.setPassword("$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7/qAt19Nu"); // admin123
                user.setRole("ADMIN");
                user.setEnabled(true);
                userService.updateRole(user.getId(), "ADMIN");
                log.info("管理员用户已重置");
            } else {
                // 创建新的管理员用户
                userService.register("admin", "admin@example.com", "admin123", "ADMIN");
                log.info("管理员用户已创建");
            }
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "管理员用户重置成功",
                "username", "admin",
                "password", "admin123"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        }
    }
}