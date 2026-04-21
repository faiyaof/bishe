"""
数据生成器 - 模拟 CodeLlama 代码生成过程
生成符合要求的日志数据并写入 MongoDB
"""

import random
import uuid
import time
from datetime import datetime, timedelta
from typing import Dict, List, Tuple
import json
from pymongo import MongoClient
from tqdm import tqdm
import textstat
import numpy as np

# MongoDB 配置
MONGO_URI = "mongodb://localhost:27017"
DB_NAME = "log_analysis_v2"
COLLECTION_NAME = "logs"

# 领域类型
DOMAINS = ["算法", "Web", "数据处理", "系统", "科学计算", "脚本化", "数据库", "机器学习", "测试", "安全"]

# 复杂度级别 1-5
COMPLEXITY_LEVELS = [1, 2, 3, 4, 5]

# 指令模板库
INSTRUCTION_TEMPLATES = {
    "算法": [
        "实现{algorithm}算法，输入一个{data_type}，返回排序后的结果",
        "编写一个函数，使用{algorithm}方法在{data_type}中查找{target}",
        "创建一个{data_structure}类，支持{operations}操作",
        "实现递归版本的{algorithm}，处理{edge_case}边界情况",
        "优化{algorithm}算法，使其时间复杂度为{complexity}",
    ],
    "Web": [
        "创建一个Flask REST API，支持{operations}操作",
        "实现用户{auth_type}认证接口",
        "编写一个处理{request_type}请求的端点",
        "创建{resource}的CRUD接口",
        "实现WebSocket实时通信功能",
    ],
    "数据处理": [
        "解析{format}格式的数据，提取{fields}字段",
        "编写数据清洗函数，处理{issue}问题",
        "实现{operation}操作，支持大数据集",
        "创建ETL管道，从{source}读取数据写入{target}",
        "编写数据验证函数，检查{constraints}约束",
    ],
    "系统": [
        "实现线程安全的{component}组件",
        "创建文件{operation}工具类",
        "编写系统监控脚本，收集{metrics}指标",
        "实现进程间通信机制",
        "创建配置管理系统",
    ],
    "科学计算": [
        "实现{operation}运算，支持矩阵操作",
        "编写数值积分函数，计算{function}的定积分",
        "创建统计分析工具，计算{statistics}",
        "实现信号处理滤波器",
        "编写图像处理算法",
    ],
    "脚本化": [
        "编写自动化脚本，执行{task}任务",
        "创建批处理工具，处理{files}文件",
        "实现定时任务调度器",
        "编写日志分析脚本",
        "创建部署自动化工具",
    ],
    "数据库": [
        "设计{database}数据库schema",
        "编写复杂查询，实现{operation}操作",
        "创建数据迁移脚本",
        "实现数据库连接池",
        "编写ORM映射类",
    ],
    "机器学习": [
        "实现{algorithm}分类器",
        "创建特征工程管道",
        "编写模型评估函数",
        "实现超参数优化",
        "创建数据增强工具",
    ],
    "测试": [
        "编写单元测试，覆盖{module}模块",
        "创建集成测试套件",
        "实现Mock测试工具",
        "编写性能测试脚本",
        "创建端到端测试用例",
    ],
    "安全": [
        "实现{algorithm}加密函数",
        "创建输入验证和清理工具",
        "编写安全的会话管理",
        "实现访问控制列表",
        "创建安全审计日志",
    ],
}

# 代码模板库
CODE_TEMPLATES = {
    "function": [
        "def {name}({params}):\n    \"\"\"{docstring}\"\"\"\n{body}\n    return {result}",
        "def {name}({params}):\n{body}\n    return {result}",
    ],
    "class": [
        "class {name}:\n    \"\"\"{docstring}\"\"\"\n    \n    def __init__(self{init_params}):\n{init_body}\n    \n    def {method}(self{method_params}):\n{method_body}\n        return {result}",
    ],
    "script": [
        "import {imports}\n\n{functions}\n\nif __name__ == '__main__':\n    {main}",
    ],
}

# 错误类型库
ERROR_TYPES = {
    "SyntaxError": [
        "SyntaxError: invalid syntax",
        "SyntaxError: unexpected EOF while parsing",
        "IndentationError: expected an indented block",
    ],
    "NameError": [
        "NameError: name '{var}' is not defined",
        "NameError: name '{func}' is not defined",
    ],
    "TypeError": [
        "TypeError: unsupported operand type(s) for +: 'int' and 'str'",
        "TypeError: '{type}' object is not subscriptable",
        "TypeError: '{func}'() missing required positional argument",
    ],
    "ImportError": [
        "ModuleNotFoundError: No module named '{module}'",
        "ImportError: cannot import name '{name}'",
    ],
    "RuntimeError": [
        "RecursionError: maximum recursion depth exceeded",
        "RuntimeError: dictionary changed size during iteration",
    ],
    "Timeout": [
        "TimeoutError: function execution exceeded {seconds}s limit",
    ],
}

class DataGenerator:
    """日志数据生成器"""
    
    def __init__(self, seed=None):
        if seed:
            random.seed(seed)
        self.generated_count = 0
        self.seeds = []
        self.stats = {
            "token_latency_ratio": 15.0,  # 默认 15ms / token
            "success_rates": {1: 0.95, 2: 0.85, 3: 0.70, 4: 0.50, 5: 0.30},
            "avg_complexity": 3
        }
        self._fetch_seeds()

    def _fetch_seeds(self):
        """从数据库抓取真实种子日志并计算统计分布"""
        try:
            client = MongoClient(MONGO_URI)
            db = client[DB_NAME]
            # 查找标记为 Seed 的真实日志
            self.seeds = list(db[COLLECTION_NAME].find({"isSeed": True}))
            if self.seeds:
                print(f"检测到 {len(self.seeds)} 条真实种子日志，正在同步特征分布...")
                
                # 计算 Token/延迟 比例
                ratios = []
                for s in self.seeds:
                    tokens = s.get("generation", {}).get("tokenOutput", 0)
                    latency = s.get("generation", {}).get("latencyMs", 0)
                    if tokens > 0:
                        ratios.append(latency / tokens)
                
                if ratios:
                    self.stats["token_latency_ratio"] = np.mean(ratios)
                
                # 计算各复杂度成功率
                for level in COMPLEXITY_LEVELS:
                    level_logs = [s for s in self.seeds if s.get("prompt", {}).get("complexity") == level]
                    if level_logs:
                        successes = [s for s in level_logs if s.get("compile", {}).get("success") is True]
                        self.stats["success_rates"][level] = len(successes) / len(level_logs)
            else:
                print("未检测到真实种子日志，将使用预设的统计模型进行模拟。")
            client.close()
        except Exception as e:
            print(f"获取种子日志失败: {e}")
    
    def generate_prompt(self) -> Dict:
        """生成指令信息"""
        domain = random.choice(DOMAINS)
        complexity = random.choice(COMPLEXITY_LEVELS)
        
        # 根据复杂度调整清晰度分布
        if complexity <= 2:
            clarity = random.uniform(0.6, 1.0)
        elif complexity == 3:
            clarity = random.uniform(0.4, 0.9)
        else:
            clarity = random.uniform(0.3, 0.8)
        
        # 生成指令文本
        template = random.choice(INSTRUCTION_TEMPLATES[domain])
        text = self._fill_template(template)
        
        # 语义解析 (De-Faking: 使用真实工具计算)
        reading_ease = textstat.flesch_reading_ease(text)
        clarity_score = min(1.0, max(0.0, (reading_ease + 100) / 200.0))
        
        # 生成约束
        constraints = []
        if random.random() > 0.5:
            constraints.append("时间复杂度O(n)")
        
        return {
            "text": text,
            "language": random.choice(["zh", "en"]),
            "domain": domain,
            "complexity": complexity,
            "clarityScore": round(float(clarity_score), 3),
            "lengthChars": len(text),
            "constraints": constraints,
        }
    
    def _fill_template(self, template: str) -> str:
        """填充模板"""
        replacements = {
            "algorithm": random.choice(["快速排序", "二分查找", "深度优先搜索", "动态规划", "贪心"]),
            "data_type": random.choice(["列表", "数组", "链表", "树", "图"]),
            "target": random.choice(["目标值", "最大值", "最小值", "第k大元素"]),
            "data_structure": random.choice(["栈", "队列", "堆", "哈希表", "二叉树"]),
            "operations": random.choice(["增删改查", "插入删除", "查找遍历"]),
            "edge_case": random.choice(["空输入", "单元素", "重复元素"]),
            "complexity": random.choice(["O(n)", "O(log n)", "O(n log n)"]),
            "auth_type": random.choice(["JWT", "OAuth", "Session"]),
            "request_type": random.choice(["GET", "POST", "PUT", "DELETE"]),
            "resource": random.choice(["用户", "订单", "商品", "文章"]),
            "format": random.choice(["JSON", "CSV", "XML", "YAML"]),
            "fields": random.choice(["姓名、年龄、邮箱", "ID、名称、价格"]),
            "issue": random.choice(["缺失值", "重复数据", "异常值", "格式不一致"]),
            "operation": random.choice(["聚合", "分组", "排序", "过滤"]),
            "source": random.choice(["数据库", "API", "文件"]),
            "target": random.choice(["数据仓库", "缓存", "报表"]),
            "constraints": random.choice(["非空", "唯一性", "范围", "格式"]),
            "component": random.choice(["队列", "缓存", "连接池", "计数器"]),
            "metrics": random.choice(["CPU、内存、磁盘", "请求量、响应时间"]),
            "function": random.choice(["sin(x)", "x^2", "e^x"]),
            "statistics": random.choice(["均值、方差、标准差", "相关系数、协方差"]),
            "task": random.choice(["备份", "清理", "部署", "测试"]),
            "files": random.choice(["日志", "配置", "数据"]),
            "database": random.choice(["MySQL", "PostgreSQL", "MongoDB"]),
            "module": random.choice(["utils", "core", "api"]),
        }
        
        try:
            return template.format(**replacements)
        except KeyError:
            return template
    
    def generate_generation(self, prompt: Dict) -> Dict:
        """生成代码生成信息"""
        complexity = prompt["complexity"]
        
        # 根据复杂度生成代码行数
        if complexity == 1:
            code_lines = random.randint(5, 15)
        elif complexity == 2:
            code_lines = random.randint(15, 30)
        elif complexity == 3:
            code_lines = random.randint(30, 60)
        elif complexity == 4:
            code_lines = random.randint(60, 100)
        else:
            code_lines = random.randint(100, 200)
        
        # Token 计算
        token_input = len(prompt["text"].split()) * 2 + random.randint(10, 50)
        token_output = code_lines * random.randint(8, 15)
        
        # 延迟计算：基于真实种子的 Token 比例分布
        ratio = self.stats["token_latency_ratio"]
        base_latency = token_output * ratio
        latency_ms = base_latency * random.uniform(0.8, 1.2) + random.randint(-50, 50)
        latency_ms = max(100, latency_ms)
        
        # 模拟 TTFT (首字延迟)
        ttft_ms = latency_ms * random.uniform(0.1, 0.3)
        
        # 生成代码
        code = self._generate_code(prompt["domain"], code_lines)
        
        return {
            "code": code,
            "codeLanguage": "python",
            "codeLengthLines": code_lines,
            "tokenInput": token_input,
            "tokenOutput": token_output,
            "latencyMs": int(latency_ms),
            "ttftMs": int(ttft_ms)
        }
    
    def _generate_code(self, domain: str, target_lines: int) -> str:
        """生成模拟代码"""
        func_name = f"{random.choice(['process', 'handle', 'compute', 'analyze', 'transform'])}_{random.randint(1000, 9999)}"
        params = ", ".join([f"param_{i}" for i in range(random.randint(1, 4))])
        
        body_lines = []
        for _ in range(target_lines - 4):
            operations = [
                f"    result = param_0 * {random.randint(1, 100)}",
                f"    temp = [{random.randint(0, 9)} for _ in range({random.randint(5, 20)})]",
                f"    value = param_0 ** {random.randint(2, 3)}",
                f"    output = str(param_0) + '{random.choice(['_', '-', '.'])}'",
                f"    data = {{'key': param_0, 'value': result}}",
            ]
            body_lines.append(random.choice(operations))
        
        body = "\n".join(body_lines)
        
        return f"""def {func_name}({params}):
    \"\"\"
    {domain} processing function
    \"\"\"
{body}
    return result"""
    
    def generate_compile_result(self, prompt: Dict, generation: Dict) -> Dict:
        """生成编译结果：基于种子学习到的成功率矩阵"""
        complexity = prompt["complexity"]
        clarity = prompt["clarityScore"]
        
        # 基础成功率从种子统计中获得
        base_rate = self.stats["success_rates"].get(complexity, 0.5)
        # 修正：清晰度对成功率的微调 (不再是主导因素，而是调节因素)
        success_rate = base_rate + (clarity - 0.5) * 0.2
        
        if random.random() < success_rate:
            return {
                "success": True,
                "errorType": None,
                "errorMessage": None,
            }
        else:
            error_type = random.choice(list(ERROR_TYPES.keys()))
            error_msg = random.choice(ERROR_TYPES[error_type])
            
            # 填充错误消息
            if "{var}" in error_msg:
                error_msg = error_msg.format(var=random.choice(["data", "result", "value"]))
            if "{func}" in error_msg:
                error_msg = error_msg.format(func=random.choice(["process", "calculate"]))
            if "{type}" in error_msg:
                error_msg = error_msg.format(type=random.choice(["list", "dict", "int"]))
            if "{module}" in error_msg:
                error_msg = error_msg.format(module=random.choice(["pandas", "numpy", "requests"]))
            if "{name}" in error_msg:
                error_msg = error_msg.format(name=random.choice(["DataFrame", "array"]))
            if "{seconds}" in error_msg:
                error_msg = error_msg.format(seconds=random.choice([5, 10, 30]))
            
            return {
                "success": False,
                "errorType": error_type,
                "errorMessage": error_msg,
            }
    
    def generate_execute_test(self, compile_result: Dict) -> Dict:
        """生成测试执行结果"""
        if not compile_result["success"]:
            return {
                "ran": False,
                "passRate": None,
                "failedCases": None,
                "timeout": False,
            }
        
        # 生成测试通过率
        pass_rate = random.uniform(0.5, 1.0)
        total_cases = random.randint(5, 20)
        failed_cases = int(total_cases * (1 - pass_rate))
        
        return {
            "ran": True,
            "passRate": round(pass_rate, 2),
            "failedCases": failed_cases,
            "timeout": random.random() < 0.05,  # 5% 概率超时
        }
    
    def generate_labels(self, compile_result: Dict, execute_test: Dict) -> Dict:
        """生成质量标签"""
        if not compile_result["success"]:
            quality_label = "bad"
        elif execute_test.get("ran") and execute_test.get("passRate", 0) >= 0.8:
            quality_label = "good"
        else:
            quality_label = "ok"
        
        # 难度标签
        if compile_result.get("errorType") in ["SyntaxError", "NameError"]:
            difficulty_bucket = "easy"
        elif compile_result.get("errorType") in ["TypeError", "ImportError"]:
            difficulty_bucket = "medium"
        else:
            difficulty_bucket = "hard"
        
        return {
            "qualityLabel": quality_label,
            "difficultyBucket": difficulty_bucket,
        }
    
    def generate_single_log(self, timestamp: datetime = None) -> Dict:
        """生成单条日志"""
        self.generated_count += 1
        
        if timestamp is None:
            timestamp = datetime.now() - timedelta(days=random.randint(0, 30))
        
        prompt = self.generate_prompt()
        generation = self.generate_generation(prompt)
        compile_result = self.generate_compile_result(prompt, generation)
        execute_test = self.generate_execute_test(compile_result)
        labels = self.generate_labels(compile_result, execute_test)
        
        return {
            "timestamp": timestamp,
            "model": {
                "name": "CodeLlama-7B",
                "version": "1.0.0",
            },
            "prompt": prompt,
            "generation": generation,
            "compile": compile_result,
            "executeTest": execute_test,
            "environment": {
                "pythonVersion": "3.11",
                "dependencies": random.sample(["numpy", "pandas", "requests", "flask", "sqlalchemy"], random.randint(1, 3)),
                "resource": {
                    "cpuCores": random.choice([4, 8, 16]),
                    "memGb": random.choice([8, 16, 32]),
                },
            },
            "meta": {
                "seed": random.randint(1, 1000000),
                "generatorVersion": "1.0.0",
                "scenario": random.choice(["baseline", "few-shot", "refine-1"]),
            },
            "labels": labels,
        }
    
    def generate_batch(self, count: int, batch_size: int = 100) -> List[Dict]:
        """批量生成日志"""
        logs = []
        total_batches = (count + batch_size - 1) // batch_size
        
        for batch_num in range(total_batches):
            current_batch_size = min(batch_size, count - len(logs))
            
            for _ in range(current_batch_size):
                # 生成过去30天内的时间戳
                timestamp = datetime.now() - timedelta(
                    days=random.randint(0, 30),
                    hours=random.randint(0, 23),
                    minutes=random.randint(0, 59)
                )
                logs.append(self.generate_single_log(timestamp))
        
        print(f"完成！共生成 {len(logs)} 条日志")
        return logs


def save_to_mongodb(logs: List[Dict]):
    """保存到 MongoDB"""
    client = MongoClient(MONGO_URI)
    db = client[DB_NAME]
    collection = db[COLLECTION_NAME]
    
    print(f"正在写入 {len(logs)} 条日志到 MongoDB...")
    
    # 批量插入
    batch_size = 1000
    for i in range(0, len(logs), batch_size):
        batch = logs[i:i + batch_size]
        collection.insert_many(batch)
        print(f"已写入 {min(i + batch_size, len(logs))} / {len(logs)}")
    
    # 创建索引
    collection.create_index("timestamp")
    collection.create_index("prompt.domain")
    collection.create_index("prompt.complexity")
    collection.create_index("compile.success")
    collection.create_index("compile.errorType")
    collection.create_index([("prompt.domain", 1), ("prompt.complexity", 1), ("compile.success", 1)])
    
    print("索引创建完成")
    print(f"数据库中现有 {collection.count_documents({})} 条记录")
    
    client.close()


def main():
    """主函数"""
    print("=" * 60)
    print("大模型代码生成日志数据生成器")
    print("=" * 60)
    
    # 生成数据
    generator = DataGenerator(seed=42)
    count = int(input("请输入要生成的日志数量（建议10000+）: ") or "10000")
    
    print(f"\n开始生成 {count} 条日志...")
    logs = generator.generate_batch(count)
    
    # 保存到 MongoDB
    save_to_mongodb(logs)
    
    print("\n" + "=" * 60)
    print("数据生成完成！")
    print("=" * 60)


if __name__ == "__main__":
    main()
