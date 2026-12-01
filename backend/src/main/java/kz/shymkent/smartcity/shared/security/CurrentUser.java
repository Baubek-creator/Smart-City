package kz.shymkent.smartcity.shared.security;

import kz.shymkent.smartcity.shared.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;

/** Static convenience accessor for "who is making this request" — used outside controllers
 *  (e.g. in {@code @Scheduled} jobs there is no current user; in application services there is). */
public final class CurrentUser {

    private CurrentUser() {}

    public static Optional<UserPrincipal> get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            return Optional.empty();
        }
        return Optional.of(principal);
    }

    public static UserPrincipal require() {
        return get().orElseThrow(() -> new UnauthorizedException("No authenticated user in context."));
    }

    public static UUID requireUserId() {
        return require().getUserId();
    }
}
