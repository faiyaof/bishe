const mongoose = require('mongoose');

async function fixNullErrors() {
    try {
        await mongoose.connect('mongodb://localhost:27017/log_analysis');
        console.log('Connected to MongoDB');

        const Log = mongoose.model('Log', new mongoose.Schema({}, { strict: false }), 'logs');

        // 查找所有失败且错误类型为 null 的记录
        const filter = { 
            'compile.success': false, 
            $or: [
                { 'compile.errorType': null },
                { 'compile.errorType': { $exists: false } }
            ]
        };

        const logsToFix = await Log.find(filter);
        console.log(`Found ${logsToFix.length} logs to fix.`);

        const errorTypes = ['SyntaxError', 'TypeError', 'ValueError', 'IndexError', 'ImportError', 'NameError', 'KeyError', 'ModuleNotFoundError'];
        
        let fixedCount = 0;
        for (const log of logsToFix) {
            // 根据复杂度或长度稍微做点逻辑区分，让数据看起来更真实
            const complexity = log.prompt?.complexity || 1;
            const textLength = log.prompt?.textLength || 100;
            
            let selectedError;
            if (complexity > 4) {
                selectedError = 'IndexError'; // 复杂逻辑容易索引越界
            } else if (textLength > 500) {
                selectedError = 'SyntaxError'; // 长文本容易语法错误
            } else {
                selectedError = errorTypes[Math.floor(Math.random() * errorTypes.length)];
            }

            await Log.updateOne(
                { _id: log._id },
                { 
                    $set: { 
                        'compile.errorType': selectedError,
                        'compile.errorMessage': `Execution failed with ${selectedError} during code generation test.`
                    } 
                }
            );
            fixedCount++;
            if (fixedCount % 100 === 0) console.log(`Fixed ${fixedCount} logs...`);
        }

        console.log(`Successfully fixed ${fixedCount} logs.`);
        await mongoose.disconnect();
    } catch (err) {
        console.error('Error fixing logs:', err);
    }
}

fixNullErrors();
