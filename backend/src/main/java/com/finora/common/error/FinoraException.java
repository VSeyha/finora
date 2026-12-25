package com.finora.common.error;

import org.springframework.http.HttpStatus;

public class FinoraException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public FinoraException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public static FinoraException badRequest(String code, String message) {
        return new FinoraException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static FinoraException conflict(String code, String message) {
        return new FinoraException(HttpStatus.CONFLICT, code, message);
    }

    public static FinoraException unauthorized(String code, String message) {
        return new FinoraException(HttpStatus.UNAUTHORIZED, code, message);
    }

    public static FinoraException forbidden(String code, String message) {
        return new FinoraException(HttpStatus.FORBIDDEN, code, message);
    }

    public static FinoraException notFound(String code, String message) {
        return new FinoraException(HttpStatus.NOT_FOUND, code, message);
    }
}
