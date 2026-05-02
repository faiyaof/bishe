"""验证 validate_generated_code 的五种场景"""
import sys
sys.path.insert(0, "d:/bishe/springboot/data-generator")
from api_generator import validate_generated_code

# 测试1: 语法正确的代码
r1 = validate_generated_code("def hello():\n    return 42")
print("[Test1 语法正确]", r1)

# 测试2: SyntaxError
r2 = validate_generated_code("def hello(\n    return 42")
print("[Test2 语法错误]", r2)

# 测试3: NameError (使用了未定义的变量)
r3 = validate_generated_code("def process():\n    result = undefined_var + 1\n    return result")
print("[Test3 未定义变量]", r3)

# 测试4: 空函数体 (只有 pass)
r4 = validate_generated_code("def placeholder():\n    pass")
print("[Test4 空函数体]", r4)

# 测试5: 使用了未导入的库
r5 = validate_generated_code("def calc():\n    arr = np.array([1,2,3])\n    return arr.mean()")
print("[Test5 未导入库]", r5)
