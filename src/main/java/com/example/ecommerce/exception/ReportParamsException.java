package com.example.ecommerce.exception;
import lombok.Getter;
import java.util.List;
import java.util.Map;
@Getter
public class ReportParamsException extends RuntimeException {
    private final List<Map<String,String>> errors;
    public ReportParamsException(List<Map<String,String>> errors) { super("Tham số báo cáo không hợp lệ"); this.errors=errors; }
}
