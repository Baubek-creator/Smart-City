package kz.shymkent.smartcity.auth.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="email_verification_tokens",schema="identity")
public class EmailVerificationToken {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Column(name="token_hash",nullable=false,unique=true) private String tokenHash;
    @Column(name="expires_at",nullable=false) private Instant expiresAt;
    @Column(name="used_at") private Instant usedAt;
    protected EmailVerificationToken() {}
    public EmailVerificationToken(UUID userId,String tokenHash,Instant expiresAt) {
        this.userId=userId;this.tokenHash=tokenHash;this.expiresAt=expiresAt;
    }
    public boolean isValid() {return usedAt==null && expiresAt.isAfter(Instant.now());}
    public void markUsed() {usedAt=Instant.now();}
    public UUID getUserId() {return userId;}
}
