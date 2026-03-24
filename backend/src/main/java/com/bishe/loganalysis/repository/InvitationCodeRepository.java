package com.bishe.loganalysis.repository;

import com.bishe.loganalysis.entity.InvitationCode;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvitationCodeRepository extends MongoRepository<InvitationCode, String> {
    
    Optional<InvitationCode> findByCode(String code);
    
    boolean existsByCode(String code);
}