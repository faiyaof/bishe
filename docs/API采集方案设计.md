# 大模型代码生成日志采集系统 - 方案设计

## 一、功能概述

系统支持两种日志数据采集模式：

| 模式 | 数据来源 | 用途 |
|------|----------|------|
| **模拟采集** | 系统内置的测试数据生成器 | 开发调试、功能演示、性能测试 |
| **代理采集** | 通过代理拦截真实大模型API调用 | 生产环境真实数据分析 |

### 核心价值

```
用户IDE/编辑器 ──请求──→ 代理服务器(本系统) ──转发──→ 大模型API
                              │
                         采集完整日志
                              │
                              ▼
                        MongoDB存储
                              │
                              ▼
                     质量分析 · 错误溯源 · 性能监控
```

---

## 二、数据模型设计

### 2.1 API Key 管理实体

```java
// ApiKeyConfig.java
@Document(collection = "api_keys")
public class ApiKeyConfig {
    @Id
    private String id;
    
    private String userId;           // 所属用户
    private String name;             // 识别名称，如"我的DeepSeek"
    private String provider;         // deepseek / openai / claude
    private String encryptedKey;     // 加密存储的真实API Key
    private String proxyKey;         // 系统生成的代理Key（用户用这个）
    private String baseUrl;          // API基础地址
    private Boolean enabled;         // 是否启用
    private Long callCount;          // 调用次数
    private LocalDateTime createdAt;
    private LocalDateTime lastUsedAt;
}
```

### 2.2 代理调用日志实体（扩展现有GenerationLog）

```java
// 在现有GenerationLog中添加字段
private String apiKeyId;            // 关联的API Key ID
private String proxyRequestId;      // 代理请求ID
private String sourceType;          // "simulation" / "proxy"
private RequestInfo request;        // 原始请求信息
private ResponseInfo response;      // 原始响应信息

@Data
public static class RequestInfo {
    private String endpoint;         // 请求的端点
    private String method;           // HTTP方法
    private Map<String, String> headers;
    private String body;             // 请求体（脱敏后）
}

@Data
public static class ResponseInfo {
    private Integer statusCode;
    private Long latencyMs;
    private String body;             // 响应体
}
```

---

## 三、后端API设计

### 3.1 API Key管理接口

```
POST   /api/proxy/keys          创建API Key
GET    /api/proxy/keys          查询用户的API Key列表
PUT    /api/proxy/keys/{id}     更新API Key
DELETE /api/proxy/keys/{id}     删除API Key
POST   /api/proxy/keys/{id}/toggle  启用/禁用
```

### 3.2 代理转发接口

```
POST   /api/proxy/v1/chat/completions    代理聊天补全（兼容OpenAI格式）
POST   /api/proxy/v1/completions         代理文本补全
GET    /api/proxy/v1/models              代理模型列表
```

### 3.3 采集日志查询接口（复用现有）

```
POST   /api/logs/query           日志查询（增加sourceType筛选）
GET    /api/logs/statistics/*    各类统计接口
```

---

## 四、代理服务核心流程

```
┌─────────────────────────────────────────────────────────────┐
│                     代理请求处理流程                          │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  1. 接收请求                                                │
│     │                                                       │
│     ▼                                                       │
│  2. 验证代理Key (Header: Authorization: Bearer proxy-xxx)   │
│     │                                                       │
│     ▼                                                       │
│  3. 查询ApiKeyConfig，获取真实API Key                       │
│     │                                                       │
│     ▼                                                       │
│  4. 记录请求开始时间                                        │
│     │                                                       │
│     ▼                                                       │
│  5. 转发请求到真实API (替换Authorization头)                 │
│     │                                                       │
│     ▼                                                       │
│  6. 接收响应                                                │
│     │                                                       │
│     ▼                                                       │
│  7. 解析响应，提取关键信息                                  │
│     - prompt内容                                            │
│     - 生成的代码                                            │
│     - token消耗                                             │
│     - 延迟时间                                              │
│     │                                                       │
│     ▼                                                       │
│  8. 异步保存GenerationLog到MongoDB                          │
│     │                                                       │
│     ▼                                                       │
│  9. 返回响应给客户端                                        │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

---

## 五、前端界面设计

### 5.1 新增页面：数据采集管理

**路由**: `/collection` 或在现有 Settings 页面添加标签页

**功能模块**:

```
┌─────────────────────────────────────────────────────────────┐
│                    数据采集管理                               │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  ┌─── 模拟采集 ──────────────────────────────────────────┐  │
│  │  [运行性能测试]  [生成测试数据]  [查看模拟日志]        │  │
│  └───────────────────────────────────────────────────────┘  │
│                                                             │
│  ┌─── API Key 管理 ─────────────────────────────────────┐  │
│  │                                                      │  │
│  │  名称        提供商      状态    调用次数    操作     │  │
│  │  ─────────────────────────────────────────────────   │  │
│  │  我的DeepSeek  DeepSeek   启用    1234      编辑删除 │  │
│  │  工作用OpenAI  OpenAI     禁用    567       编辑删除 │  │
│  │                                                      │  │
│  │  [+ 添加API Key]                                     │  │
│  └───────────────────────────────────────────────────────┘  │
│                                                             │
│  ┌─── 代理使用说明 ─────────────────────────────────────┐  │
│  │                                                      │  │
│  │  将你的代码编辑器API地址改为：                        │  │
│  │  https://your-domain/api/proxy/v1                    │  │
│  │                                                      │  │
│  │  使用代理Key作为Authorization：                       │  │
│  │  Authorization: Bearer proxy_xxxxxxxxxxxx            │  │
│  │                                                      │  │
│  │  [复制配置]  [下载VSCode插件配置]                     │  │
│  └───────────────────────────────────────────────────────┘  │
│                                                             │
│  ┌─── 采集统计 ─────────────────────────────────────────┐  │
│  │  总采集量: 12,345    今日新增: 123    活跃Key: 3     │  │
│  └───────────────────────────────────────────────────────┘  │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 5.2 添加API Key弹窗

```
┌─────────────────────────────────────────┐
│           添加 API Key                   │
├─────────────────────────────────────────┤
│  名称: [________________]               │
│                                         │
│  提供商: ○ DeepSeek  ○ OpenAI  ○ Claude│
│                                         │
│  API Key: [________________________]    │
│                                         │
│  Base URL: [_______________________]    │
│  (可选，留空使用默认地址)                │
│                                         │
│       [取消]            [保存]          │
└─────────────────────────────────────────┘
```

---

## 六、安全设计

### 6.1 API Key 存储安全

- 真实API Key使用AES加密后存储到数据库
- 前端展示时只显示前4位和后4位，如 `sk-a...xxxx`
- 代理Key与真实Key分离，用户只接触代理Key

### 6.2 代理Key格式

```
proxy_{provider}_{random_32_chars}
示例: proxy_deepseek_a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6
```

### 6.3 请求日志脱敏

- 请求/响应中的敏感头信息自动脱敏
- API Key在日志中只记录ID，不记录真实值

---

## 七、实现步骤

### Phase 1: 基础设施（预计2天）

1. 创建 `ApiKeyConfig` 实体类
2. 创建 `ApiKeyRepository`
3. 创建 `ApiKeyService`（加密/解密、CRUD）
4. 创建 `ProxyController`（Key管理接口）
5. 扩展 `GenerationLog` 实体，添加代理相关字段

### Phase 2: 代理服务（预计3天）

6. 创建 `ProxyService`（请求转发核心逻辑）
7. 实现请求拦截和日志采集
8. 支持流式响应（SSE）的代理转发
9. 添加请求限流和熔断保护

### Phase 3: 前端界面（预计2天）

10. 创建 `Collection.vue` 页面
11. 实现API Key CRUD界面
12. 实现代理配置展示和复制功能
13. 集成到路由和导航菜单

### Phase 4: 数据分析增强（预计1天）

14. 在统计接口中增加数据来源维度
15. 在日志查询中增加sourceType筛选
16. 添加代理采集专属的数据看板

---

## 八、使用场景示例

### 场景1: VS Code + Continue 插件

用户配置 Continue 插件使用代理地址：

```json
{
  "models": [{
    "title": "My DeepSeek",
    "model": "deepseek-coder",
    "apiBase": "https://your-domain/api/proxy/v1",
    "apiKey": "proxy_deepseek_a1b2c3d4..."
  }]
}
```

### 场景2: Cursor 编辑器

在 Cursor 设置中修改 API 地址和 Key。

### 场景3: 自定义代码调用

```python
import openai

client = openai.OpenAI(
    base_url="https://your-domain/api/proxy/v1",
    api_key="proxy_openai_xxxxxxxx"
)

response = client.chat.completions.create(
    model="gpt-4",
    messages=[{"role": "user", "content": "写一个排序算法"}]
)
```

---

## 九、技术要点

### 9.1 流式响应处理

大模型API通常支持SSE流式响应，代理需要正确处理：

```java
@GetMapping("/proxy/v1/chat/completions")
public SseEmitter proxyChatCompletion() {
    SseEmitter emitter = new SseEmitter();
    // 转发流式响应，同时采集完整内容
    return emitter;
}
```

### 9.2 异步日志存储

使用 `@Async` 异步保存日志，不阻塞代理响应：

```java
@Async
public void saveProxyLog(GenerationLog log) {
    mongoTemplate.save(log);
}
```

### 9.3 请求限流

使用 `RateLimiter` 保护代理服务：

```java
private final Map<String, RateLimiter> limiters = new ConcurrentHashMap<>();

public void checkRateLimit(String apiKeyId) {
    limiters.computeIfAbsent(apiKeyId, k -> RateLimiter.create(10.0))
            .acquire();
}
```
