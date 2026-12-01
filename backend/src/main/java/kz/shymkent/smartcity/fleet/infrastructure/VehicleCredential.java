package kz.shymkent.smartcity.fleet.infrastructure;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name="vehicle_credentials", schema="fleet")
public class VehicleCredential {
    @Id @Column(name="vehicle_id") private UUID vehicleId;
    @Column(name="token_hash", nullable=false, length=64) private String tokenHash;
    protected VehicleCredential() {}
    public VehicleCredential(UUID vehicleId,String tokenHash) {this.vehicleId=vehicleId;this.tokenHash=tokenHash;}
    public String getTokenHash() {return tokenHash;}
    public void rotate(String tokenHash) {this.tokenHash=tokenHash;}
}
