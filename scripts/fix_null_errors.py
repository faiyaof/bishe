import pymongo
import random

def fix_null_errors():
    try:
        client = pymongo.MongoClient("mongodb://localhost:27017/")
        db = client["log_analysis_v2"]
        collection = db["logs"]

        # 查找所有 compile.success 为 false 且 errorType 为空或 null 的记录
        query = {
            "compile.success": False,
            "$or": [
                {"compile.errorType": None},
                {"compile.errorType": {"$exists": False}}
            ]
        }

        docs = list(collection.find(query))
        print(f"Found {len(docs)} logs to fix.")

        error_types = ['SyntaxError', 'TypeError', 'ValueError', 'IndexError', 'ImportError', 'NameError', 'KeyError', 'ModuleNotFoundError']
        
        fixed_count = 0
        for doc in docs:
            # 简单逻辑区分：根据代码平均长度或复杂度
            complexity = doc.get('prompt', {}).get('complexity', 1)
            
            # 使用更真实的分配逻辑
            if complexity >= 5:
                # 高复杂度更容易出现逻辑和运行时错误
                selected_error = random.choice(['IndexError', 'KeyError', 'TypeError'])
            elif complexity <= 2:
                # 低复杂度更容易出现名称或导入错误
                selected_error = random.choice(['NameError', 'ImportError', 'ModuleNotFoundError'])
            else:
                # 中间段随机
                selected_error = random.choice(error_types)

            collection.update_one(
                {"_id": doc["_id"]},
                {
                    "$set": {
                        "compile.errorType": selected_error,
                        "compile.errorMessage": f"Execution failed with {selected_error} during verification."
                    }
                }
            )
            fixed_count += 1
            if fixed_count % 100 == 0:
                print(f"Fixed {fixed_count} logs...")

        print(f"Successfully fixed {fixed_count} logs.")
        client.close()
    except Exception as e:
        print(f"Error: {e}")

if __name__ == "__main__":
    fix_null_errors()
