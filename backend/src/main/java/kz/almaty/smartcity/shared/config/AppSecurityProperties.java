package kz.almaty.smartcity.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public class AppSecurityProperties {

    private final Jwt jwt = new Jwt();
    private final Lockout lockout = new Lockout();
    private final Password password = new Password();
    private final Mfa mfa = new Mfa();

    public Jwt getJwt() { return jwt; }
    public Lockout getLockout() { return lockout; }
    public Password getPassword() { return password; }
    public Mfa getMfa() { return mfa; }

    public static class Jwt {
        private int accessTokenTtlMinutesStaff = 30;
        private int accessTokenTtlMinutesCitizen = 30;
        private int refreshTokenTtlDays = 30;
        private String privateKey;
        private String publicKey;
        /** Public keys of earlier signing keys, comma-separated, so tokens signed before a rotation stay valid until they expire. */
        private String previousPublicKeys;
        public String getPreviousPublicKeys() { return previousPublicKeys; }
        public void setPreviousPublicKeys(String v) { this.previousPublicKeys = v; }

        public int getAccessTokenTtlMinutesStaff() { return accessTokenTtlMinutesStaff; }
        public void setAccessTokenTtlMinutesStaff(int v) { this.accessTokenTtlMinutesStaff = v; }
        public int getAccessTokenTtlMinutesCitizen() { return accessTokenTtlMinutesCitizen; }
        public void setAccessTokenTtlMinutesCitizen(int v) { this.accessTokenTtlMinutesCitizen = v; }
        public int getRefreshTokenTtlDays() { return refreshTokenTtlDays; }
        public void setRefreshTokenTtlDays(int v) { this.refreshTokenTtlDays = v; }
        public String getPrivateKey() { return privateKey; }
        public void setPrivateKey(String v) { this.privateKey = v; }
        public String getPublicKey() { return publicKey; }
        public void setPublicKey(String v) { this.publicKey = v; }
    }

    public static class Lockout {
        private int maxAttempts = 5;
        private int windowMinutes = 15;
        private int lockoutMinutes = 30;

        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int v) { this.maxAttempts = v; }
        public int getWindowMinutes() { return windowMinutes; }
        public void setWindowMinutes(int v) { this.windowMinutes = v; }
        public int getLockoutMinutes() { return lockoutMinutes; }
        public void setLockoutMinutes(int v) { this.lockoutMinutes = v; }
    }

    public static class Password {
        private int minLength = 10;

        public int getMinLength() { return minLength; }
        public void setMinLength(int v) { this.minLength = v; }
    }

    public static class Mfa {
        private String issuer = "SmartAlmaty";
        private String encryptionKey;
        /** Earlier MFA encryption keys, comma-separated; secrets are re-encrypted with the current key on start. */
        private String previousEncryptionKeys;
        public String getPreviousEncryptionKeys() { return previousEncryptionKeys; }
        public void setPreviousEncryptionKeys(String v) { this.previousEncryptionKeys = v; }
        private String requiredRoles = "";

        public String getEncryptionKey() { return encryptionKey; }
        public void setEncryptionKey(String v) { this.encryptionKey = v; }
        public String getIssuer() { return issuer; }
        public void setIssuer(String v) { this.issuer = v; }
        public String getRequiredRoles() { return requiredRoles; }
        public void setRequiredRoles(String v) { this.requiredRoles = v; }
    }
}
