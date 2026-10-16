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
import jakarta.servlet.http.HttpServletRequest;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.core.JsonParseException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(FieldValidationException.class)
    public ResponseEntity<ErrorResponse> fieldValidation(FieldValidationException ex, HttpServletRequest request) {
        return badRequest(ex.getCode(), ex.getMessage(), ex.getErrors(), request);
    }

    @ExceptionHandler(ReportParamsException.class)
    public ResponseEntity<Map<String,Object>> reportParams(ReportParamsException ex) {
        return ResponseEntity.badRequest().body(Map.of("code","INVALID_REPORT_PARAMS","message",ex.getMessage(),
                "timestamp",java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")),"errors",ex.getErrors()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> invalidJson(HttpMessageNotReadableException ex, HttpServletRequest request) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof JsonParseException parse) {
                String location = parse.getLocation() == null ? ""
                        : " tại dòng " + parse.getLocation().getLineNr() + ", cột " + parse.getLocation().getColumnNr();
                return badRequest("INVALID_JSON", "JSON không đúng cú pháp" + location
                        + ". Kiểm tra dấu ngoặc, dấu phẩy và dấu nháy kép.", Map.of("body", "JSON không đúng cú pháp"), request);
            }
            if (cause instanceof MismatchedInputException mismatch) {
                String field = mismatch.getPath().stream().map(ref -> ref.getFieldName() != null
                        ? ref.getFieldName() : "[" + ref.getIndex() + "]").collect(java.util.stream.Collectors.joining("."));
                if (field.isEmpty()) field = "body";
                String message = "Trường " + field + " " + expectedType(mismatch.getTargetType());
                return badRequest("VALIDATION_ERROR", message, Map.of(field, message), request);
            }
            cause = cause.getCause();
        }
        return badRequest("INVALID_JSON", "Request body bị thiếu hoặc không đọc được JSON", Map.of("body", "Cần gửi JSON hợp lệ trong request body"), request);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> missingPart(MissingServletRequestPartException ex, HttpServletRequest request) {
        String message = "Thiếu trường multipart " + ex.getRequestPartName();
        return badRequest("VALIDATION_ERROR", message, Map.of(ex.getRequestPartName(), message), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> wrongParameterType(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String message = "Tham số " + ex.getName() + " sai kiểu dữ liệu hoặc giá trị không hợp lệ";
        return badRequest("VALIDATION_ERROR", message, Map.of(ex.getName(), message), request);
    }

    private ResponseEntity<ErrorResponse> badRequest(String code, String message, Map<String, String> errors, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(400).error("Bad Request").code(code).message(message).errors(errors)
                .path(request.getRequestURI()).build());
    }

    private String expectedType(Class<?> type) {
        if (type == String.class) return "phải là chuỗi ký tự";
        if (type == Integer.class || type == Long.class || type == int.class || type == long.class) return "phải là số nguyên";
        if (type == Boolean.class || type == boolean.class) return "phải là true hoặc false";
        if (type != null && Number.class.isAssignableFrom(type)) return "phải là số";
        if (type != null && type.isEnum()) return "phải là một trong các giá trị: " + java.util.Arrays.toString(type.getEnumConstants());
        return "sai kiểu dữ liệu hoặc cấu trúc JSON";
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
    public ResponseEntity<ErrorResponse> handleDuplicateResourceException(DuplicateResourceException ex, HttpServletRequest request) {
        ErrorResponse error = ErrorResponse.builder()
                .timestamp(java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)))
                .status(HttpStatus.CONFLICT.value())
                .error("Conflict")
                .code(ex.getCode())
                .message(ex.getMessage())
                .errors(ex.getErrors())
                .path(request.getRequestURI())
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
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, java.util.Set<String>> collected = new java.util.TreeMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            boolean empty = fieldError.getRejectedValue() == null
                    || fieldError.getRejectedValue() instanceof String value && value.isBlank();
            boolean hasRequiredError = ex.getBindingResult().getFieldErrors(fieldError.getField()).stream()
                    .anyMatch(error -> "NotBlank".equals(error.getCode()) || "NotNull".equals(error.getCode()) || "NotEmpty".equals(error.getCode()));
            if (empty && hasRequiredError && !("NotBlank".equals(fieldError.getCode())
                    || "NotNull".equals(fieldError.getCode()) || "NotEmpty".equals(fieldError.getCode()))) continue;
            collected.computeIfAbsent(fieldError.getField(), key -> new java.util.TreeSet<>())
                    .add(fieldError.getDefaultMessage() == null ? "Trường không hợp lệ" : fieldError.getDefaultMessage());
        }
        Map<String, String> fieldErrors = new java.util.LinkedHashMap<>();
        collected.forEach((field, messages) -> fieldErrors.put(field, String.join("; ", messages)));
        return badRequest("VALIDATION_ERROR", String.join("; ", fieldErrors.values()), fieldErrors, request);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleOptimisticLockException(ObjectOptimisticLockingFailureException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(7)));
        body.put("status", HttpStatus.CONFLICT.value());
        body.put("error", "Conflict");
        body.put("code", "CONCURRENT_MODIFICATION");
        String message = "Sản phẩm vừa được cập nhật hoặc có người đang thanh toán cùng một lúc. Vui lòng thử lại!";
        if (ex.getPersistentClassName() != null && ex.getPersistentClassName().toLowerCase().contains("voucher")) {
            message = "Mã voucher vừa được cập nhật hoặc sử dụng trong giao dịch khác. Vui lòng thử lại!";
        }
        body.put("message", message);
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
