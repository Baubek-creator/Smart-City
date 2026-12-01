package kz.shymkent.smartcity.fleet.application;

import kz.shymkent.smartcity.fleet.infrastructure.*;
import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class DeviceCredentialService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final VehicleCredentialRepository credentials;
    private final VehicleRepository vehicles;
    public DeviceCredentialService(VehicleCredentialRepository credentials, VehicleRepository vehicles) {
        this.credentials=credentials;this.vehicles=vehicles;
    }
    @Transactional
    public String provision(UUID id) {
        if(!vehicles.existsById(id)) throw new ResourceNotFoundException("Vehicle not found.");
        byte[] key = new byte[32]; RANDOM.nextBytes(key);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(key);
        credentials.findById(id).ifPresentOrElse(c -> c.rotate(hash(token)),
                () -> credentials.save(new VehicleCredential(id, hash(token))));
        return token; // one-time, never stored in plaintext
    }
    @Transactional(readOnly=true)
    public void authorize(UUID vehicleId, String token) {
        if(token==null || token.length()<40 || token.length()>128) throw new ForbiddenException("Invalid device credential.");
        var record = credentials.findById(vehicleId).orElseThrow(() -> new ForbiddenException("Invalid device credential."));
        if(!MessageDigest.isEqual(record.getTokenHash().getBytes(StandardCharsets.US_ASCII),
                hash(token).getBytes(StandardCharsets.US_ASCII)))
            throw new ForbiddenException("Invalid device credential.");
    }
    private static String hash(String token) {
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}
        catch(Exception ex) {throw new IllegalStateException(ex);}
    }
}
