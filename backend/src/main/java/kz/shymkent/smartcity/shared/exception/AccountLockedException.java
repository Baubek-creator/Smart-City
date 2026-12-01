package kz.shymkent.smartcity.shared.exception;

import org.springframework.http.HttpStatus;

public class AccountLockedException extends ApplicationException {
    public AccountLockedException(String message) {
        super("ACCOUNT_LOCKED", message, HttpStatus.LOCKED);
    }
}
