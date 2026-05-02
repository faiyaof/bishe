package com.bishe.loganalysis.controller;

import com.bishe.loganalysis.config.JwtTokenProvider;
import com.bishe.loganalysis.entity.User;
import com.bishe.loganalysis.service.InvitationCodeService;
import com.bishe.loganalysis.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, String> request) {
        try {
            String role = request.get("role");
            String invitationCode = request.get("invitationCode");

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

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/list")
    public ResponseEntity<?> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{userId}/role")
    public ResponseEntity<Map<String, Object>> updateRole(
            @PathVariable String userId,
            @RequestBody Map<String, String> request) {
        try {
            userService.updateRole(userId, request.get("role"));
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

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> deleteUser(@PathVariable String userId) {
        userService.deleteUser(userId);
        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "用户删除成功"
        ));
    }

    @PostMapping("/reset-admin")
    public ResponseEntity<Map<String, Object>> resetAdmin(@RequestBody Map<String, String> request) {
        String secretKey = request.get("secretKey");

        if (!"reset-admin-2024".equals(secretKey)) {
            return ResponseEntity.status(403).body(Map.of(
                "success", false,
                "message", "密钥无效"
            ));
        }

        try {
            Optional<User> adminUser = userService.getByUsername("admin");

            if (adminUser.isPresent()) {
                User user = adminUser.get();
                user.setPassword("$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7/qAt19Nu");
                user.setRole("ADMIN");
                user.setEnabled(true);
                userService.updateRole(user.getId(), "ADMIN");
                log.info("管理员用户已重置");
            } else {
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
