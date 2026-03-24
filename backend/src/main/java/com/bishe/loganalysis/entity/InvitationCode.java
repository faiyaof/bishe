package com.bishe.loganalysis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "invitation_codes")
public class InvitationCode {
    
    @Id
    private String id;
    
    @Indexed(unique = true)
    private String code;
    
    private String createdBy;
    
    private Integer maxUses;
    
    private Integer usedCount;
    
    private Boolean enabled;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime expiresAt;
}