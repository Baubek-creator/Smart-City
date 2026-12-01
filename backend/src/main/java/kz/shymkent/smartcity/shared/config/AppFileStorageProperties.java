package kz.shymkent.smartcity.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Binds {@code app.filestorage.*} (see application.yml). Only {@code local} is
 *  implemented in this pass -- an S3/MinIO adapter behind the same
 *  {@code filestorage.application.FileStorageService} interface is the documented next
 *  step for a real deployment (see {@code filestorage/infrastructure/package-info.java}). */
@ConfigurationProperties(prefix = "app.filestorage")
public class AppFileStorageProperties {

    private String backend = "local";
    private String localRoot = "./data/attachments";
    private int signedUrlTtlMinutes = 10;

    public String getBackend() { return backend; }
    public void setBackend(String backend) { this.backend = backend; }
    public String getLocalRoot() { return localRoot; }
    public void setLocalRoot(String localRoot) { this.localRoot = localRoot; }
    public int getSignedUrlTtlMinutes() { return signedUrlTtlMinutes; }
    public void setSignedUrlTtlMinutes(int signedUrlTtlMinutes) { this.signedUrlTtlMinutes = signedUrlTtlMinutes; }
}
