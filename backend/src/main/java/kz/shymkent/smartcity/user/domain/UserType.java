package kz.shymkent.smartcity.user.domain;

/** Staff and citizens share the identity.users table but are distinct namespaces for
 *  email/phone uniqueness (BR-USR-05) and drive very different onboarding flows. */
public enum UserType {
    STAFF, CITIZEN
}
