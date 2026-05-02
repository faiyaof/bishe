package com.bishe.loganalysis.repository;

import com.bishe.loganalysis.entity.TestRecord;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface TestRecordRepository extends MongoRepository<TestRecord, String> {
    List<TestRecord> findTop20ByOrderByCreatedAtDesc();
}
