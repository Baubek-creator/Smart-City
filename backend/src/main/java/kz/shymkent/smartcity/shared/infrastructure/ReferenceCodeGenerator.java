package kz.shymkent.smartcity.shared.infrastructure;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

/**
 * Thin wrapper around {@code config.generate_reference_code(prefix)} (see
 * {@code V1__init_identity_org.sql}) -- reused by every module that hands citizens a
 * human-facing tracking code (complaint reference numbers "CMP-2026-000123", appointment
 * confirmation codes "APT-2026-000045"). Deliberately calls the DB function instead of
 * re-implementing the same year+sequence formatting in Java: one shared sequence, one
 * format, defined exactly once.
 */
@Component
public class ReferenceCodeGenerator {

    private final EntityManager entityManager;

    public ReferenceCodeGenerator(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public String next(String prefix) {
        return (String) entityManager
                .createNativeQuery("select config.generate_reference_code(:prefix)")
                .setParameter("prefix", prefix)
                .getSingleResult();
    }
}
