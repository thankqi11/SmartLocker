package vn.smartlocker.service;

public class BusinessException extends RuntimeException {
    public BusinessException(String message) { super(message); }

    public static final class InvalidCode extends BusinessException {
        public InvalidCode(String message) { super(message); }
    }
}
