package kz.shymkent.smartcity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Smart Shymkent — modular monolith entry point.
 *
 * Each top-level package under {@code kz.shymkent.smartcity} (auth, user, referencedata,
 * complaint, filestorage, task, appointment, gis, ai, dashboard, report, notification,
 * audit, admin) is a self-contained module with its own domain / application /
 * infrastructure / presentation sub-packages. Modules communicate only through
 * interfaces and in-process domain events (see {@code shared.event}) — never by reaching
 * into another module's repository or entity directly. This boundary is enforced by the
 * ArchUnit test suite in {@code backend/src/test/.../ModuleBoundaryTest.java} (Phase 8/14).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableAsync
@EnableScheduling
public class SmartShymkentApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartShymkentApplication.class, args);
    }
}
