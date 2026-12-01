import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
    java
    id("org.springframework.boot") version "3.3.4"
    id("io.spring.dependency-management") version "1.1.6"
}

group = "kz.shymkent"
version = "0.1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}

repositories {
    mavenCentral()
}

val jjwtVersion = "0.12.6"
val totpVersion = "1.7.1"
val bucket4jVersion = "8.10.1"
val archunitVersion = "1.3.0"

dependencies {
    // Core web + validation
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")

    // API documentation (Swagger UI / OpenAPI) -- generated automatically from the
    // existing @RestController classes, no per-endpoint annotation work required.
    // Exposed at /swagger-ui/index.html; SecurityConfig permits it explicitly below.
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.6.0")

    // Security
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")
    implementation("dev.samstevens.totp:totp:$totpVersion")
    implementation("com.bucket4j:bucket4j-core:$bucket4jVersion")
    implementation("com.github.ben-manes.caffeine:caffeine:3.1.8")
    // Spring Security's Argon2PasswordEncoder (SR-AUTH-02) delegates to Bouncy Castle's
    // Argon2BytesGenerator at runtime but does NOT pull it in transitively -- without this,
    // every call to encode()/matches() throws NoClassDefFoundError at runtime (compiles fine,
    // fails on first login/register). Discovered via real docker-compose testing; see
    // CONTINUATION.md.
    runtimeOnly("org.bouncycastle:bcprov-jdk18on:1.78.1")

    // Persistence
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    // Maps PostGIS GEOGRAPHY/GEOMETRY columns (complaint.complaints.geolocation,
    // org.districts.boundary, fleet.vehicles.last_position) to JTS Point/MultiPolygon
    // entity fields. Added for the mini-projects pass (GIS map, fleet GPS) -- see
    // CONTINUATION.md "Mini-projects" section. Version matches the Hibernate ORM 6.5.x
    // line bundled by Spring Boot 3.3.4.
    implementation("org.hibernate.orm:hibernate-spatial:6.5.2.Final")

    // QR code generation for appointment booking confirmations (mini-project #6).
    // NOT a new transitive risk: dev.samstevens.totp:totp already pulls in
    // com.google.zxing:core + :javase for MFA enrollment QR codes (see TotpService) --
    // these two lines just make that dependency direct and version-pinned instead of
    // relying on totp's transitive version.
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.zxing:javase:3.5.3")

    // Async / events already included in spring-boot-starter (ApplicationEventPublisher)
    implementation("org.springframework.boot:spring-boot-starter-aop")

    // Reports (Phase 11) - declared now so the `report` module skeleton compiles once implemented
    implementation("org.apache.poi:poi-ooxml:5.3.0")
    implementation("com.itextpdf:itext7-core:8.0.5")

    // Mail (Phase 12)
    implementation("org.springframework.boot:spring-boot-starter-mail")

    // Lombok (reduces boilerplate risk across 14 modules)
    compileOnly("org.projectlombok:lombok:1.18.34")
    annotationProcessor("org.projectlombok:lombok:1.18.34")

    // Dev
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    // Test
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("com.tngtech.archunit:archunit-junit5:$archunitVersion")
    testImplementation("org.testcontainers:junit-jupiter:1.20.1")
    testImplementation("org.testcontainers:postgresql:1.20.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.named<BootJar>("bootJar") {
    archiveFileName.set("smart-shymkent-backend.jar")
}
