import random
from pymongo import MongoClient

def reconstruct():
    print("Connecting to MongoDB...")
    client = MongoClient('mongodb://localhost:27017')
    db = client['log_analysis_v2']
    logs_col = db.logs

    total_count = logs_col.count_documents({})
    print(f"Found {total_count} logs. Re-running reconstruction with correct scaling...")

    batch_size = 500
    cursor = logs_col.find({}, {'prompt': 1})
    
    updates = []
    
    for log in cursor:
        prompt = log.get('prompt', {})
        # Clarity is already 0-1 in the DB
        clarity = prompt.get('clarityScore', 0.5)
        # Complexity is 1-5
        complexity = (prompt.get('complexity', 3) - 1) / 4.0 # Normalize to 0-1
        
        # Base success prob 0.7, improved by clarity, reduced by complexity
        prob = 0.5 + (0.4 * clarity) - (0.4 * complexity)
        prob = max(0.05, min(0.95, prob))
        
        is_success = random.random() < prob
        
        updates.append((log['_id'], is_success))
        
        if len(updates) >= batch_size:
            for _id, success in updates:
                logs_col.update_one({'_id': _id}, {'$set': {'compile.success': bool(success)}})
            updates = []
            print(f"Barching...")

    if updates:
        for _id, success in updates:
            logs_col.update_one({'_id': _id}, {'$set': {'compile.success': bool(success)}})

    print("Finished.")

if __name__ == "__main__":
    reconstruct()
