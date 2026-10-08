package com.example.ecommerce.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;


import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ReportParamsException.class)
    public ResponseEntity<Map<String,Object>> reportParams(ReportParamsException ex) {
        return ResponseEntity.badRequest().body(Map.of("code","INVALID_REPORT_PARAMS","message",ex.getMessage(),
                "timestamp",java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")),"errors",ex.getErrors()));
    }

    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String,Object>> invalidRequest(Exception ex) {
        return ResponseEntity.badRequest().body(Map.of("code","VALIDATION_ERROR","message","Dữ liệu không hợp lệ",
                "timestamp",java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> uploadTooLarge(Exception ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of(
                "code", "UPLOAD_TOO_LARGE", "message", "Dung lượng upload vượt giới hạn cho phép.",
                "timestamp", java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))));
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<Map<String, Object>> handleBusinessRule(BusinessRuleException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of("code", ex.getCode(), "message", ex.getMessage(),
                "timestamp", java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFoundException(ResourceNotFoundException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.NOT_FOUND.value())
                .error("Not Found")
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateResourceException(DuplicateResourceException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.CONFLICT.value())
                .error("Conflict")
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(error, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(DataConstraintException.class)
    public ResponseEntity<ErrorResponse> handleDataConstraintException(DataConstraintException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Bad Request")
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(TokenRefreshException.class)
    public ResponseEntity<ErrorResponse> handleTokenRefreshException(TokenRefreshException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.UNAUTHORIZED.value())
                .error("Unauthorized")
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(error, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentialsException(BadCredentialsException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.UNAUTHORIZED.value())
                .error("Unauthorized")
                .message("Tên đăng nhập hoặc mật khẩu không chính xác.")
                .build();
        return new ResponseEntity<>(error, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.FORBIDDEN.value())
                .error("Forbidden")
                .message("Bạn không có quyền thực hiện thao tác này.")
                .build();
        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ErrorResponse> handleDisabledException(DisabledException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.FORBIDDEN.value())
                .error("Forbidden")
                .message("Tài khoản của bạn đã bị vô hiệu hóa hoặc ngừng hoạt động. Vui lòng liên hệ quản trị viên.")
                .build();
        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ErrorResponse> handleLockedException(LockedException ex) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.FORBIDDEN.value())
                .error("Forbidden")
                .message("Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.")
                .build();
        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Bad Request")
                .code("VALIDATION_ERROR")
                .message("Dữ liệu gửi lên không hợp lệ")
                .errors(fieldErrors)
                .build();
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleOptimisticLockException(ObjectOptimisticLockingFailureException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)));
        body.put("status", HttpStatus.CONFLICT.value());
        body.put("error", "Conflict");
        body.put("code", "CONCURRENT_MODIFICATION");
        body.put("message", "Sản phẩm vừa được cập nhật hoặc có người đang thanh toán cùng một lúc. Vui lòng thử lại!");
        return new ResponseEntity<>(body, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        ex.printStackTrace();
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Internal Server Error: " + ex.getClass().getName())
                .message(ex.getMessage() != null ? ex.getMessage() : ex.toString())
                .build();
        return new ResponseEntity<>(error, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
