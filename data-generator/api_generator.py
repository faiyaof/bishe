"""
API 增强版日志数据批量采集脚本 (V3.0)
====================================
三层架构：
  1. 主路径：调用免费 LLM API (DeepSeek / 阿里云百炼) 生成真实代码
  2. 编译层：使用 Python compile() 进行真实语法校验
  3. 兜底层：API 不可用时无缝切换回概率模拟

使用方法：
  1. 在项目根目录 .env 文件中配置 BASE_URL / API_KEY / MODEL_NAME
  2. 运行: python api_generator.py
  3. 按提示输入生成数量 (建议 10000+)

数据将写入 MongoDB log_analysis_v2.logs
"""

import os
import sys
import random
import time
import math
import re
import json
import requests
import datetime
import numpy as np
import textstat
from typing import Dict, List
from pymongo import MongoClient
from tqdm import tqdm
from dotenv import load_dotenv

# 加载环境变量
load_dotenv(os.path.join(os.path.dirname(__file__), '..', '.env'))

# ============================================
# 配置
# ============================================
MONGO_URI = "mongodb://localhost:27017"
DB_NAME = "log_analysis_v2"
COLLECTION_NAME = "logs"

DOMAINS = ["算法", "Web", "数据处理", "系统", "科学计算", "脚本化", "数据库", "机器学习", "测试", "安全"]
COMPLEXITY_LEVELS = [1, 2, 3, 4, 5]

# 指令模板库 (覆盖 10 个领域 x 多种变体)
INSTRUCTION_TEMPLATES = {
    "算法": [
        "用 Python 实现快速排序算法，输入一个整数列表，返回排序后的结果",
        "编写一个函数，使用二分查找在有序数组中查找目标值，返回索引",
        "创建一个栈类，支持 push、pop、peek 和 is_empty 操作",
        "实现递归版本的斐波那契数列，处理负数输入的边界情况",
        "编写深度优先搜索(DFS)遍历图的函数",
        "实现一个最小堆数据结构，支持插入和删除最小元素",
        "用 Python 实现 KMP 字符串匹配算法",
        "编写函数计算两个字符串的编辑距离",
    ],
    "Web": [
        "用 Flask 创建一个 REST API，支持用户的增删改查操作",
        "实现一个 JWT 认证中间件",
        "编写一个处理文件上传的 Flask 端点",
        "创建商品管理的 CRUD 接口，包含分页查询",
        "用 Python 实现一个简单的 WebSocket 聊天服务器",
        "编写一个 Flask 限流装饰器，限制每分钟请求次数",
    ],
    "数据处理": [
        "解析 JSON 格式的日志数据，提取时间戳和错误信息字段",
        "编写数据清洗函数，处理 CSV 文件中的缺失值和重复数据",
        "实现一个 ETL 管道，从 CSV 读取数据进行转换后写入字典",
        "编写数据验证函数，检查邮箱格式和手机号的合法性",
        "用 pandas 实现数据分组聚合，计算各类别的均值和标准差",
    ],
    "系统": [
        "实现一个线程安全的计数器类，支持并发递增",
        "创建一个文件批量重命名工具",
        "编写系统监控脚本，收集 CPU 和内存使用率",
        "实现一个简单的进程池管理器",
        "创建一个配置文件解析器，支持 YAML 和 JSON 格式",
    ],
    "科学计算": [
        "用 numpy 实现矩阵乘法和转置运算",
        "编写数值积分函数，用梯形法计算定积分",
        "创建统计分析工具，计算均值、方差和标准差",
        "实现一个简单的线性回归拟合函数",
        "编写函数执行快速傅里叶变换(FFT)",
    ],
    "脚本化": [
        "编写自动化备份脚本，将指定目录打包压缩",
        "创建批处理工具，批量转换图片格式",
        "实现一个简单的定时任务调度器",
        "编写日志分析脚本，统计错误出现的频率",
        "创建一个自动化部署脚本，支持 SSH 远程执行命令",
    ],
    "数据库": [
        "用 Python 创建 SQLite 数据库并设计用户表 schema",
        "编写 MongoDB 聚合管道查询，实现分组统计",
        "创建数据库迁移脚本，添加新字段并回填数据",
        "实现一个简单的数据库连接池",
        "编写 SQLAlchemy ORM 映射类，实现一对多关系",
    ],
    "机器学习": [
        "用 scikit-learn 实现一个 KNN 分类器",
        "创建特征工程管道，实现标准化和独热编码",
        "编写模型评估函数，计算准确率、精确率和召回率",
        "实现网格搜索进行超参数优化",
        "创建数据增强工具，对文本数据进行同义词替换",
    ],
    "测试": [
        "编写 pytest 单元测试，覆盖一个计算器类的所有方法",
        "创建集成测试套件，测试 REST API 的完整流程",
        "实现一个 Mock 测试工具，模拟外部 API 调用",
        "编写性能测试脚本，使用 timeit 对比不同排序算法",
        "创建端到端测试用例，验证用户注册登录流程",
    ],
    "安全": [
        "用 Python 实现 AES 加密和解密函数",
        "创建输入验证工具，防止 SQL 注入和 XSS 攻击",
        "编写安全的密码哈希和验证函数",
        "实现基于角色的访问控制列表(RBAC)",
        "创建安全审计日志记录器",
    ],
}


# ============================================
# API 调用模块
# ============================================
def call_code_api(instruction: str) -> dict:
    """
    调用 LLM API 生成代码
    返回: {code, latencyMs, tokenInput, tokenOutput}
    """
    base_url = os.getenv("BASE_URL")
    api_key = os.getenv("API_KEY")
    model_env = os.getenv("MODEL_NAME", "deepseek-coder")
    
    # 支持逗号分隔的多个模型实现负载均衡并发
    models = [m.strip() for m in model_env.split(',') if m.strip()]
    model_name = random.choice(models) if models else "deepseek-coder"

    if not base_url or not api_key:
        raise RuntimeError("API 配置缺失，请在 .env 中设置 BASE_URL 和 API_KEY")

    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json"
    }
    payload = {
        "model": model_name,
        "messages": [
            {
                "role": "system",
                "content": "你是一个 Python 代码生成助手。请直接输出 Python 代码，用 ```python 代码块包裹。不要输出解释文字。"
            },
            {
                "role": "user",
                "content": instruction
            }
        ],
        "temperature": 0.7,
        "max_tokens": 2048
    }

    start = time.time()
    resp = requests.post(base_url, headers=headers, json=payload, timeout=60)
    latency = int((time.time() - start) * 1000)
    resp.raise_for_status()
    data = resp.json()

    # 兼容 OpenAI / 阿里云百炼 / DeepSeek 的返回结构
    if "choices" in data and data["choices"]:
        content = data["choices"][0].get("message", {}).get("content", "")
    else:
        content = data.get("output", {}).get("text", "") if isinstance(data.get("output"), dict) else data.get("output", "")

    # 提取代码块
    code_match = re.search(r"```(?:python)?\n?(.*?)```", content, re.DOTALL)
    code_text = code_match.group(1).strip() if code_match else content.strip()

    usage = data.get("usage", {})
    return {
        "code": code_text,
        "latencyMs": latency,
        "tokenInput": usage.get("prompt_tokens", 0),
        "tokenOutput": usage.get("completion_tokens", 0),
        "model": model_name
    }


# ============================================
# 模拟兜底模块
# ============================================
def simulate_code_generation(instruction: str, domain: str, complexity: int) -> dict:
    """当 API 不可用时的纯模拟兜底"""
    # 根据复杂度生成代码行数
    line_ranges = {1: (5, 15), 2: (15, 30), 3: (30, 60), 4: (60, 100), 5: (100, 200)}
    lo, hi = line_ranges.get(complexity, (20, 50))
    code_lines = random.randint(lo, hi)

    func_name = f"{random.choice(['process', 'handle', 'compute', 'analyze'])}_{random.randint(1000, 9999)}"
    params = ", ".join([f"param_{i}" for i in range(random.randint(1, 4))])

    body_lines = []
    for _ in range(max(1, code_lines - 4)):
        ops = [
            f"    result = param_0 * {random.randint(1, 100)}",
            f"    temp = [{random.randint(0, 9)} for _ in range({random.randint(5, 20)})]",
            f"    value = param_0 ** {random.randint(2, 3)}",
            f"    data = {{'key': param_0, 'value': {random.randint(1, 50)}}}",
        ]
        body_lines.append(random.choice(ops))
    body = "\n".join(body_lines)

    code = f'def {func_name}({params}):\n    """{domain} processing"""\n{body}\n    return result'

    token_output = code_lines * random.randint(8, 15)
    sim_latency = int(300 + token_output * random.uniform(12, 22) + np.random.normal(0, 150))
    sim_latency = max(200, sim_latency)

    return {
        "code": code,
        "latencyMs": sim_latency,
        "tokenInput": len(instruction.split()) * 2 + random.randint(10, 50),
        "tokenOutput": token_output
    }


# ============================================
# 多层代码校验管线 (Multi-Stage Validation Pipeline)
# ============================================
def validate_generated_code(code_text: str) -> dict:
    """
    三层代码校验管线:
      第一层: compile()   — 语法/编译期校验 (SyntaxError, IndentationError)
      第二层: pyflakes    — 静态分析校验   (NameError, ImportError)
      第三层: ast 结构分析 — 代码质量校验   (IncompleteImplementation, EmptyReturn)

    返回: {
        "success": bool,
        "errorType": str or None,
        "errorMessage": str or None,
        "validationStage": str  # "compile" | "static_analysis" | "structural" | "passed"
    }
    """
    import ast as ast_module

    # ── 第一层: 编译期语法校验 ──
    try:
        compile(code_text, "<api_generated>", "exec")
    except SyntaxError as se:
        return {
            "success": False,
            "errorType": "SyntaxError",
            "errorMessage": f"line {se.lineno}: {se.msg}",
            "validationStage": "compile"
        }
    except Exception as e:
        return {
            "success": False,
            "errorType": type(e).__name__,
            "errorMessage": str(e),
            "validationStage": "compile"
        }

    # ── 第二层: pyflakes 静态分析 (捕获运行时才会暴露的引用错误) ──
    try:
        from pyflakes import checker as pyflakes_checker

        tree = ast_module.parse(code_text)
        result = pyflakes_checker.Checker(tree, '<api_generated>')

        # 将 pyflakes 消息类型映射为标准 Python 异常名
        PYFLAKES_ERROR_MAP = {
            'UndefinedName':      'NameError',       # 使用了未定义的变量/函数
            'UndefinedLocal':     'NameError',       # 局部变量在赋值前被引用
            'UndefinedExport':    'NameError',       # __all__ 中包含未定义的名称
            'DuplicateArgument':  'SyntaxError',     # 函数参数重名
            'LateFutureImport':   'SyntaxError',     # __future__ 导入位置错误
        }

        for msg in result.messages:
            msg_type = type(msg).__name__
            if msg_type in PYFLAKES_ERROR_MAP:
                return {
                    "success": False,
                    "errorType": PYFLAKES_ERROR_MAP[msg_type],
                    "errorMessage": str(msg).strip(),
                    "validationStage": "static_analysis"
                }
    except ImportError:
        pass  # pyflakes 未安装，跳过此层
    except Exception:
        pass  # 分析异常，不阻断管线

    # ── 第三层: AST 结构性分析 (检测代码质量缺陷) ──
    try:
        tree = ast_module.parse(code_text)

        for node in ast_module.walk(tree):
            # 检测空函数体 (只有 pass 或 ... 的占位符函数)
            if isinstance(node, (ast_module.FunctionDef, ast_module.AsyncFunctionDef)):
                body = node.body
                # 过滤掉 docstring
                non_doc = [
                    stmt for stmt in body
                    if not (isinstance(stmt, ast_module.Expr)
                            and isinstance(getattr(stmt, 'value', None), ast_module.Constant)
                            and isinstance(stmt.value.value, str))
                ]
                if not non_doc:
                    return {
                        "success": False,
                        "errorType": "IncompleteImplementation",
                        "errorMessage": f"Function '{node.name}' has empty body (placeholder only)",
                        "validationStage": "structural"
                    }
                if len(non_doc) == 1 and isinstance(non_doc[0], ast_module.Pass):
                    return {
                        "success": False,
                        "errorType": "IncompleteImplementation",
                        "errorMessage": f"Function '{node.name}' only contains 'pass' statement",
                        "validationStage": "structural"
                    }
    except Exception:
        pass

    return {
        "success": True,
        "errorType": None,
        "errorMessage": None,
        "validationStage": "passed"
    }


# ============================================
# 核心：日志条目构建
# ============================================
def build_log_entry(instruction: str, domain: str, complexity: int, use_api: bool = True) -> Dict:
    """
    构建单条日志记录
    三层架构：API 真实生成 → 真实编译校验 → 模拟兜底
    """
    # ── 第一层：本地指标计算 (textstat 双轨制) ──
    length = len(instruction)
    word_count = len(instruction.split())
    tokens_in = max(5, int(word_count * 1.3 + (length - word_count * 5) * 0.2))

    difficult_words = textstat.difficult_words(instruction)
    lexicon_count = max(1, textstat.lexicon_count(instruction))
    calc_complexity = min(5, max(1, int(difficult_words / lexicon_count * 25)))
    # 使用传入的 complexity 而非计算值，确保分布均匀
    final_complexity = complexity

    reading_ease = textstat.flesch_reading_ease(instruction)
    base_clarity = (reading_ease + 100) / 200.0
    
    # 标点符号分析 (计算长句比例)
    punctuations = [',', '。', '，', '.', '?', '？', '!', '！', '；', ';', '\n']
    punc_count = sum(1 for c in instruction if c in punctuations)
    avg_sentence_len = length / max(1, punc_count)
    
    # 惩罚：缺乏停顿的长难句
    if avg_sentence_len > 12:
        base_clarity -= (avg_sentence_len - 12) * 0.03
        
    # 惩罚：过短的上下文
    if length < 15:
        base_clarity -= 0.3
        
    clarity = min(1.0, max(0.1, base_clarity))

    # ── 第二层：API 真实生成 + 真实编译校验 ──
    api_used = False
    generated_code = ""
    real_latency = 0
    real_token_in = 0
    real_token_out = 0
    is_success = True
    error_type = None
    error_msg = None

    if use_api:
        try:
            api_res = call_code_api(instruction)
            api_used = True
            generated_code = api_res["code"]
            real_latency = api_res["latencyMs"]
            real_token_in = api_res["tokenInput"]
            real_token_out = api_res["tokenOutput"]
            used_model_name = api_res.get("model", os.getenv("MODEL_NAME", "CodeLlama-7B"))

            # 多层代码校验管线 (compile → pyflakes → AST)
            validation = validate_generated_code(generated_code)
            is_success = validation["success"]
            error_type = validation["errorType"]
            error_msg = validation["errorMessage"]

        except Exception as api_err:
            api_used = False
            used_model_name = "CodeLlama-7B"
            # 静默降级，下面走兜底

    # ── 第三层：模拟兜底 ──
    if not api_used:
        used_model_name = "CodeLlama-7B"
        sim = simulate_code_generation(instruction, domain, final_complexity)
        generated_code = sim["code"]
        real_latency = sim["latencyMs"]
        real_token_in = sim["tokenInput"]
        real_token_out = sim["tokenOutput"]

        # 模拟成功率
        base_prob = 0.72
        base_prob += (clarity - 0.5) * 0.4
        base_prob -= (final_complexity - 3) * 0.12
        if length > 100:
            base_prob -= math.log10(length / 100.0 + 1) * 0.15
        if domain in ["系统", "安全"]:
            base_prob -= 0.08
        final_prob = max(0.01, min(0.99, base_prob + random.uniform(-0.03, 0.03)))
        is_success = random.random() < final_prob

        if not is_success:
            error_type = random.choice([
                'SyntaxError', 'NameError', 'TypeError',
                'ImportError', 'RuntimeError', 'Timeout'
            ])
            error_msg = f"Simulated {error_type} in generated code"

    # ── 组装日志记录 ──
    return {
        "timestamp": datetime.datetime.now() - datetime.timedelta(
            days=random.randint(0, 30),
            hours=random.randint(0, 23),
            minutes=random.randint(0, 59)
        ),
        "model": {
            "name": used_model_name if api_used else "CodeLlama-7B",
            "version": "api" if api_used else "sim-1.0",
        },
        "prompt": {
            "text": instruction,
            "language": random.choice(["zh", "en"]),
            "domain": domain,
            "complexity": final_complexity,
            "clarityScore": round(float(clarity), 3),
            "lengthChars": length,
            "constraints": ["时间复杂度O(n)"] if random.random() > 0.5 else [],
        },
        "generation": {
            "code": generated_code,
            "codeLanguage": "python",
            "codeLengthLines": generated_code.count("\n") + 1,
            "tokenInput": real_token_in,
            "tokenOutput": real_token_out if real_token_out > 0 else len(generated_code.split()) * 2,
            "latencyMs": real_latency,
            "ttftMs": random.randint(120, 400),
            "source": "api" if api_used else "simulation",
        },
        "compile": {
            "success": is_success,
            "errorType": error_type,
            "errorMessage": error_msg,
        },
        "executeTest": {
            "ran": is_success,
            "passRate": round(random.uniform(0.5, 1.0), 2) if is_success else None,
            "failedCases": random.randint(0, 5) if is_success else None,
            "timeout": random.random() < 0.05 if is_success else False,
        },
        "environment": {
            "pythonVersion": "3.11",
            "dependencies": random.sample(["numpy", "pandas", "requests", "flask", "sqlalchemy"], random.randint(1, 3)),
            "resource": {
                "cpuCores": random.choice([4, 8, 16]),
                "memGb": random.choice([8, 16, 32]),
            },
        },
        "labels": {
            "qualityLabel": "good" if is_success else "bad",
            "difficultyBucket": {1: "easy", 2: "easy", 3: "medium", 4: "hard", 5: "hard"}.get(final_complexity, "medium"),
        },
        "meta": {
            "seed": random.randint(1, 1000000),
            "generatorVersion": "3.0.0-api",
            "scenario": random.choice(["baseline", "few-shot", "refine-1"]),
        },
        "sourceType": "api" if api_used else "simulated",
    }


# ============================================
# 批量生成与写入
# ============================================
def generate_and_save(count: int, use_api: bool = True, batch_size: int = 50):
    """批量生成日志并写入 MongoDB"""
    client = MongoClient(MONGO_URI)
    db = client[DB_NAME]
    collection = db[COLLECTION_NAME]

    print(f"\n{'='*60}")
    print(f"  日志数据采集器 V3.0 ({'API 模式' if use_api else '纯模拟模式'})")
    print(f"  目标数量: {count} 条")
    print(f"{'='*60}\n")

    api_success_count = 0
    sim_fallback_count = 0
    compile_success_count = 0
    compile_fail_count = 0
    batch = []
    
    def degrade_clarity(text):
        """故意降低指令清晰度，产生低质量数据"""
        # 1. 移除全部常规标点，变成缺乏停顿的长难句
        for p in [",", "，", "。", ".", "?", "？", "!", "！", ";", "；"]:
            text = text.replace(p, "")
        
        # 2. 注入口语化、含糊不清的噪音词
        noise = ["那个什么", "随便弄一下", "就是说", "你懂的", "或者其他也行", "大概齐写个", "不要太复杂", "能跑就行"]
        words = list(text)
        for _ in range(random.randint(1, 3)):
            insert_pos = random.randint(0, len(words))
            words.insert(insert_pos, random.choice(noise))
            
        # 3. 故意重复
        if len(words) > 5:
            repeat_pos = random.randint(0, len(words)-5)
            words.insert(repeat_pos, "".join(words[repeat_pos:repeat_pos+3]))
            
        return "".join(words)

    for i in tqdm(range(count), desc="生成进度", ncols=80):
        # 随机选择领域和复杂度
        domain = random.choice(DOMAINS)
        complexity = random.choices(COMPLEXITY_LEVELS, weights=[25, 25, 25, 15, 10])[0]

        # 选择指令
        templates = INSTRUCTION_TEMPLATES.get(domain, INSTRUCTION_TEMPLATES["算法"])
        instruction = random.choice(templates)
        
        # 约 40% 的概率故意生成“低清晰度”的指令，以铺满 < 60% 的数据分布区间
        if random.random() < 0.40:
            instruction = degrade_clarity(instruction)

        # 构建日志
        log = build_log_entry(instruction, domain, complexity, use_api=use_api)
        batch.append(log)

        # 统计
        if log["generation"]["source"] == "api":
            api_success_count += 1
        else:
            sim_fallback_count += 1
        if log["compile"]["success"]:
            compile_success_count += 1
        else:
            compile_fail_count += 1

        # 批量写入
        if len(batch) >= batch_size:
            collection.insert_many(batch)
            batch = []

        # API 模式下添加延迟，避免触发限流
        if use_api and log["generation"]["source"] == "api":
            time.sleep(0.3)

    # 写入剩余数据
    if batch:
        collection.insert_many(batch)

    # 创建索引 (使用 try-except 忽略已存在但名称不同的索引冲突)
    from pymongo.errors import OperationFailure
    indexes_to_create = [
        "timestamp",
        "prompt.domain",
        "prompt.complexity",
        "compile.success",
        "compile.errorType",
        [("prompt.domain", 1), ("prompt.complexity", 1), ("compile.success", 1)]
    ]
    for idx in indexes_to_create:
        try:
            collection.create_index(idx)
        except OperationFailure:
            pass # 索引已存在且冲突，忽略

    total = collection.count_documents({})
    client.close()

    # 打印统计
    print(f"\n{'='*60}")
    print(f"  ✅ 数据采集完成!")
    print(f"{'='*60}")
    print(f"  本次生成: {count} 条")
    print(f"  API 真实生成: {api_success_count} 条")
    print(f"  模拟兜底:     {sim_fallback_count} 条")
    print(f"  编译成功:     {compile_success_count} 条")
    print(f"  编译失败:     {compile_fail_count} 条")
    print(f"  数据库总量:   {total} 条")
    print(f"{'='*60}\n")


# ============================================
# 主入口
# ============================================
def main():
    print("=" * 60)
    print("  大模型代码生成日志数据采集器 V3.0")
    print("  支持：DeepSeek / 阿里云百炼 / SiliconFlow")
    print("=" * 60)

    # 检测 API 配置
    base_url = os.getenv("BASE_URL")
    api_key = os.getenv("API_KEY")
    has_api = bool(base_url and api_key and api_key != "sk-your-api-key-here")

    if has_api:
        print(f"\n  ✅ 检测到 API 配置: {os.getenv('MODEL_NAME', 'unknown')}")
        print(f"     Endpoint: {base_url[:50]}...")
        mode = input("\n  选择模式 [1] API+兜底(推荐) [2] 纯模拟: ").strip() or "1"
        use_api = mode == "1"
    else:
        print("\n  ⚠️ 未检测到 API 配置，将使用纯模拟模式")
        print("  (如需使用 API，请在 .env 中配置 BASE_URL 和 API_KEY)")
        use_api = False

    count = int(input("\n  请输入要生成的日志数量（建议10000+）: ") or "10000")
    generate_and_save(count, use_api=use_api)


if __name__ == "__main__":
    main()
