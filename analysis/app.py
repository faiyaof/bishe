"""
Flask 数据分析服务
提供机器学习分析、特征重要性计算、异常检测等功能
"""

import os
import joblib
from flask import Flask, jsonify, request
from flask_cors import CORS
import pandas as pd
import numpy as np
from sklearn.ensemble import RandomForestClassifier, IsolationForest
from sklearn.preprocessing import LabelEncoder, StandardScaler
from sklearn.model_selection import train_test_split
from sklearn.metrics import accuracy_score
from pymongo import MongoClient
from bson import ObjectId
import logging

app = Flask(__name__)
CORS(app)

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

# MongoDB 连接
MONGO_URI = "mongodb://localhost:27017"
DB_NAME = "log_analysis_v2"

# 模型緩存目錄
MODEL_DIR = os.path.join(os.path.dirname(__file__), "model_cache")
os.makedirs(MODEL_DIR, exist_ok=True)
MODEL_PATH = os.path.join(MODEL_DIR, "rf_model.pkl")
ENCODER_PATH = os.path.join(MODEL_DIR, "le_domain.pkl")

def get_db():
    client = MongoClient(MONGO_URI)
    return client[DB_NAME]

def convert_objectid(obj):
    """将 ObjectId 转换为字符串"""
    if isinstance(obj, ObjectId):
        return str(obj)
    if isinstance(obj, dict):
        return {k: convert_objectid(v) for k, v in obj.items()}
    if isinstance(obj, list):
        return [convert_objectid(i) for i in obj]
    return obj

def train_and_save_model(db):
    """訓練隨機森林模型並快取 (供預測使用)"""
    logger.info("開始訓練預測模型...")
    projection = {
        "prompt.domain": 1,
        "prompt.complexity": 1,
        "prompt.clarityScore": 1,
        "prompt.lengthChars": 1,
        "generation.codeLengthLines": 1,
        "compile.success": 1
    }
    # 限制 10000 筆作為訓練資料，避免 OOM
    logs = list(db.logs.find({}, projection).sort("_id", -1).limit(10000))
    
    if len(logs) < 20:
        raise ValueError("資料量不足，至少需要20條記錄以訓練預測模型")
        
    df = pd.DataFrame([
        {
            "domain": log.get("prompt", {}).get("domain"),
            "complexity": log.get("prompt", {}).get("complexity"),
            "clarity_score": log.get("prompt", {}).get("clarityScore"),
            "text_length": log.get("prompt", {}).get("lengthChars"),
            "code_lines": log.get("generation", {}).get("codeLengthLines"),
            "success": log.get("compile", {}).get("success"),
        }
        for log in logs
    ])
    
    df = df.dropna()
    
    if len(df) < 20:
        raise ValueError("有效訓練資料不足")
        
    le_domain = LabelEncoder()
    df["domain_encoded"] = le_domain.fit_transform(df["domain"].fillna("unknown"))
    
    feature_columns = ["domain_encoded", "complexity", "clarity_score", "text_length", "code_lines"]
    X = df[feature_columns].values
    y = df["success"].astype(int).values
    
    model = RandomForestClassifier(n_estimators=100, random_state=42)
    model.fit(X, y)
    
    joblib.dump(model, MODEL_PATH)
    joblib.dump(le_domain, ENCODER_PATH)
    logger.info("模型訓練完成並已快取到本地")
    return model, le_domain

@app.route('/health', methods=['GET'])
def health_check():
    return jsonify({"status": "healthy", "service": "analysis"})

@app.route('/api/analysis/feature-importance', methods=['GET'])
def get_feature_importance():
    """获取特征重要性分析"""
    try:
        db = get_db()
        projection = {
            "prompt.domain": 1,
            "prompt.complexity": 1,
            "prompt.clarityScore": 1,
            "prompt.lengthChars": 1,
            "generation.codeLengthLines": 1,
            "generation.tokenInput": 1,
            "generation.tokenOutput": 1,
            "generation.latencyMs": 1,
            "compile.success": 1
        }
        logs = list(db.logs.find({}, projection).sort("_id", -1).limit(10000))
        
        if len(logs) < 10:
            return jsonify({
                "success": False,
                "message": "数据量不足，至少需要10条记录"
            }), 400
        
        # 转换为 DataFrame
        df = pd.DataFrame([
            {
                "domain": log.get("prompt", {}).get("domain"),
                "complexity": log.get("prompt", {}).get("complexity"),
                "clarity_score": log.get("prompt", {}).get("clarityScore"),
                "text_length": log.get("prompt", {}).get("lengthChars"),
                "code_lines": log.get("generation", {}).get("codeLengthLines"),
                "token_input": log.get("generation", {}).get("tokenInput"),
                "token_output": log.get("generation", {}).get("tokenOutput"),
                "latency_ms": log.get("generation", {}).get("latencyMs"),
                "success": log.get("compile", {}).get("success"),
            }
            for log in logs
        ])
        
        # 数据预处理
        df = df.dropna()
        
        if len(df) < 10:
            return jsonify({
                "success": False,
                "message": "有效数据不足"
            }), 400
        
        # 编码分类变量
        le_domain = LabelEncoder()
        df["domain_encoded"] = le_domain.fit_transform(df["domain"].fillna("unknown"))
        
        # 特征列
        feature_columns = [
            "domain_encoded", "complexity", "clarity_score",
            "text_length", "code_lines", "token_output", "latency_ms"
        ]
        
        X = df[feature_columns].values
        y = df["success"].astype(int).values
        
        # 标准化
        scaler = StandardScaler()
        X_scaled = scaler.fit_transform(X)
        
        # 训练随机森林
        model = RandomForestClassifier(n_estimators=100, random_state=42)
        model.fit(X_scaled, y)
        
        # 特征重要性
        importance = dict(zip(feature_columns, model.feature_importances_))
        importance = {k: round(float(v), 4) for k, v in importance.items()}
        
        # 排序
        sorted_importance = dict(sorted(importance.items(), key=lambda x: x[1], reverse=True))
        
        # 模型评估
        X_train, X_test, y_train, y_test = train_test_split(X_scaled, y, test_size=0.2, random_state=42)
        model.fit(X_train, y_train)
        y_pred = model.predict(X_test)
        accuracy = accuracy_score(y_test, y_pred)
        
        # 生成洞察
        insights = generate_insights(sorted_importance, accuracy)
        
        return jsonify({
            "success": True,
            "feature_importance": sorted_importance,
            "model_accuracy": round(accuracy, 4),
            "insights": insights
        })
        
    except Exception as e:
        logger.error(f"特征重要性分析失败: {e}")
        return jsonify({"success": False, "message": str(e)}), 500

def generate_insights(importance, accuracy):
    """生成分析洞察"""
    insights = []
    
    feature_names = {
        "domain_encoded": "指令领域",
        "complexity": "指令复杂度",
        "clarity_score": "指令清晰度",
        "text_length": "指令长度",
        "code_lines": "代码行数",
        "token_output": "Token消耗",
        "latency_ms": "生成耗时"
    }
    
    insights.append(f"模型预测准确率达到 {accuracy*100:.1f}%，能够有效预测代码生成成功率")
    
    top_features = list(importance.items())[:3]
    for feature, imp in top_features:
        name = feature_names.get(feature, feature)
        insights.append(f"{name}是影响代码生成成功的关键因素（重要性: {imp*100:.1f}%）")
    
    if importance.get("clarity_score", 0) > 0.15:
        insights.append("建议：提高指令清晰度可以显著提升代码生成成功率")
    
    if importance.get("complexity", 0) > 0.15:
        insights.append("建议：降低指令复杂度有助于获得更好的生成结果")
    
    return insights

@app.route('/api/analysis/anomalies', methods=['GET'])
def detect_anomalies():
    """异常检测（孤立森林 + 3σ原则）"""
    try:
        db = get_db()
        projection = {
            "prompt.domain": 1,
            "prompt.complexity": 1,
            "generation.latencyMs": 1,
            "generation.tokenOutput": 1,
            "compile.success": 1
        }
        logs = list(db.logs.find({}, projection).sort("_id", -1).limit(10000))
        
        if len(logs) < 20:
            return jsonify({
                "success": False,
                "message": "数据量不足，至少需要20条记录"
            }), 400
        
        # 转换为 DataFrame
        df = pd.DataFrame([
            {
                "id": str(log.get("_id")),
                "domain": log.get("prompt", {}).get("domain"),
                "complexity": log.get("prompt", {}).get("complexity"),
                "latency_ms": log.get("generation", {}).get("latencyMs", 0),
                "token_output": log.get("generation", {}).get("tokenOutput", 0),
                "success": log.get("compile", {}).get("success", False),
            }
            for log in logs
        ])
        
        df = df.dropna()
        
        # 使用孤立森林检测异常
        features = ["latency_ms", "token_output", "complexity"]
        X = df[features].values
        
        scaler = StandardScaler()
        X_scaled = scaler.fit_transform(X)
        
        iso_forest = IsolationForest(contamination=0.1, random_state=42)
        df["anomaly_score"] = iso_forest.fit_predict(X_scaled)
        
        # 3σ原则检测
        mean_latency = df["latency_ms"].mean()
        std_latency = df["latency_ms"].std()
        upper_bound = mean_latency + 3 * std_latency
        
        df["is_outlier_3sigma"] = df["latency_ms"] > upper_bound
        
        # 合并异常
        anomalies = df[(df["anomaly_score"] == -1) | (df["is_outlier_3sigma"])]
        
        result = []
        for _, row in anomalies.head(50).iterrows():
            result.append({
                "id": row["id"],
                "domain": row["domain"],
                "complexity": row["complexity"],
                "latency_ms": row["latency_ms"],
                "token_output": row["token_output"],
                "success": row["success"],
                "is_isolation_forest": row["anomaly_score"] == -1,
                "is_3sigma": row["is_outlier_3sigma"],
                "threshold": round(upper_bound, 2)
            })
        
        return jsonify({
            "success": True,
            "anomalies": result,
            "total_anomalies": len(anomalies),
            "threshold_3sigma": round(upper_bound, 2)
        })
        
    except Exception as e:
        logger.error(f"异常检测失败: {e}")
        return jsonify({"success": False, "message": str(e)}), 500

@app.route('/api/analysis/correlations', methods=['GET'])
def get_correlations():
    """获取特征相关性分析"""
    try:
        db = get_db()
        projection = {
            "prompt.complexity": 1,
            "prompt.clarityScore": 1,
            "prompt.lengthChars": 1,
            "generation.codeLengthLines": 1,
            "generation.tokenOutput": 1,
            "generation.latencyMs": 1,
            "compile.success": 1
        }
        logs = list(db.logs.find({}, projection).sort("_id", -1).limit(10000))
        
        if len(logs) < 10:
            return jsonify({"success": False, "message": "数据量不足"}), 400
        
        # 转换为 DataFrame
        df = pd.DataFrame([
            {
                "complexity": log.get("prompt", {}).get("complexity"),
                "clarity_score": log.get("prompt", {}).get("clarityScore"),
                "text_length": log.get("prompt", {}).get("lengthChars"),
                "code_lines": log.get("generation", {}).get("codeLengthLines"),
                "token_output": log.get("generation", {}).get("tokenOutput"),
                "latency_ms": log.get("generation", {}).get("latencyMs"),
                "success": 1 if log.get("compile", {}).get("success") else 0,
            }
            for log in logs
        ])
        
        df = df.dropna()
        
        # 计算相关性矩阵
        corr_matrix = df.corr()
        
        # 转换为字典
        corr_dict = {}
        for col in corr_matrix.columns:
            corr_dict[col] = {k: round(float(v), 3) for k, v in corr_matrix[col].items()}
        
        # 找出强相关
        strong_correlations = []
        for i, col1 in enumerate(df.columns):
            for col2 in df.columns[i+1:]:
                corr_value = corr_matrix.loc[col1, col2]
                if abs(corr_value) > 0.5:
                    strong_correlations.append({
                        "feature1": col1,
                        "feature2": col2,
                        "correlation": round(float(corr_value), 3)
                    })
        
        return jsonify({
            "success": True,
            "correlation_matrix": corr_dict,
            "strong_correlations": strong_correlations
        })
        
    except Exception as e:
        logger.error(f"相关性分析失败: {e}")
        return jsonify({"success": False, "message": str(e)}), 500

@app.route('/api/analysis/text-features', methods=['GET'])
def analyze_text_features():
    """指令文本特征分析"""
    try:
        db = get_db()
        projection = {
            "prompt.text": 1,
            "compile.success": 1
        }
        logs = list(db.logs.find({}, projection).sort("_id", -1).limit(10000))
        
        if len(logs) < 10:
            return jsonify({"success": False, "message": "数据量不足"}), 400
        
        # 分析指令文本特征
        text_features = []
        for log in logs:
            prompt_text = log.get("prompt", {}).get("text", "")
            
            # 基本特征
            features = {
                "length": len(prompt_text),
                "word_count": len(prompt_text.split()),
                "has_example": "example" in prompt_text.lower() or "示例" in prompt_text,
                "has_constraint": "must" in prompt_text.lower() or "should" in prompt_text.lower(),
                "question_count": prompt_text.count("?"),
                "success": log.get("compile", {}).get("success", False)
            }
            text_features.append(features)
        
        df = pd.DataFrame(text_features)
        
        # 按成功/失败分组统计
        success_stats = df[df["success"] == True].mean()
        fail_stats = df[df["success"] == False].mean()
        
        # 安全處理 NaN
        return jsonify({
            "success": True,
            "success_avg": {
                "length": round(float(success_stats["length"]), 2) if pd.notna(success_stats["length"]) else 0,
                "word_count": round(float(success_stats["word_count"]), 2) if pd.notna(success_stats["word_count"]) else 0,
                "has_example_rate": round(float(success_stats["has_example"]) * 100, 2) if pd.notna(success_stats["has_example"]) else 0
            },
            "fail_avg": {
                "length": round(float(fail_stats["length"]), 2) if pd.notna(fail_stats["length"]) else 0,
                "word_count": round(float(fail_stats["word_count"]), 2) if pd.notna(fail_stats["word_count"]) else 0,
                "has_example_rate": round(float(fail_stats["has_example"]) * 100, 2) if pd.notna(fail_stats["has_example"]) else 0
            }
        })
        
    except Exception as e:
        logger.error(f"文本特征分析失败: {e}")
        return jsonify({"success": False, "message": str(e)}), 500

@app.route('/api/analysis/predict', methods=['POST'])
def predict_success():
    """预测代码生成成功概率"""
    try:
        data = request.json or {}
        
        if not os.path.exists(MODEL_PATH) or not os.path.exists(ENCODER_PATH):
            db = get_db()
            try:
                model, le_domain = train_and_save_model(db)
            except ValueError as ve:
                return jsonify({"success": False, "message": str(ve)}), 400
        else:
            model = joblib.load(MODEL_PATH)
            le_domain = joblib.load(ENCODER_PATH)
        
        # 预测输入
        input_domain = data.get("domain", "算法")
        try:
            input_domain_encoded = le_domain.transform([input_domain])[0]
        except ValueError:
            input_domain_encoded = 0
        
        input_features = [[
            input_domain_encoded,
            data.get("complexity", 3),
            data.get("clarity_score", 0.5),
            data.get("text_length", 100),
            data.get("code_lines", 30)
        ]]
        
        # 预测
        probability = model.predict_proba(input_features)[0]
        
        return jsonify({
            "success": True,
            "success_probability": round(float(probability[1]) * 100, 2),
            "failure_probability": round(float(probability[0]) * 100, 2),
            "prediction": "success" if probability[1] > 0.5 else "failure"
        })
        
    except Exception as e:
        logger.error(f"预测失败: {e}")
        return jsonify({"success": False, "message": str(e)}), 500

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5000, debug=True)
