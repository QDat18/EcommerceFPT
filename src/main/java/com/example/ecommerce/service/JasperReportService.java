package com.example.ecommerce.service;

import com.example.ecommerce.repository.ReportDefinitionRepository;
import com.example.ecommerce.exception.BusinessRuleException;
import lombok.RequiredArgsConstructor;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.export.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import javax.sql.DataSource;
import java.io.ByteArrayOutputStream;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class JasperReportService {

    private final ReportDefinitionRepository definitions;
    private final ReportParamValidator validator;
    private final DataSource dataSource;
    private final Map<String, JasperReport> compiled = new ConcurrentHashMap<>();

    public Export export(String code, String format, Map<String, Object> input) {
        var definition = definitions.find(code);
        Map<String, Object> values = validator.validate(definition, input);
        if (!"PDF".equals(format) && !"XLSX".equals(format)) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "format phải là PDF hoặc XLSX");
        }
        Map<String, Object> parameters = new HashMap<>();
        values.forEach((name, value) -> parameters.put(name, value instanceof LocalDate date ? java.sql.Date.valueOf(date) : value));
        parameters.put("REPORT_LOCALE", Locale.forLanguageTag("vi-VN"));
        parameters.put("REPORT_TIME_ZONE", TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        parameters.put("exportedAt", LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        JasperReport report = compiled.computeIfAbsent(definition.templatePath(), this::compile);
        try (var connection = dataSource.getConnection(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            JasperPrint print = JasperFillManager.fillReport(report, parameters, connection);
            if ("PDF".equals(format)) {
                JasperExportManager.exportReportToPdfStream(print, out); 
            }else {
                JRXlsxExporter exporter = new JRXlsxExporter();
                exporter.setExporterInput(new SimpleExporterInput(print));
                exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
                SimpleXlsxReportConfiguration config = new SimpleXlsxReportConfiguration();
                config.setDetectCellType(true);
                config.setRemoveEmptySpaceBetweenRows(true);
                config.setWhitePageBackground(false);
                exporter.setConfiguration(config);
                exporter.exportReport();
            }
            String from = ((LocalDate) values.get("fromDate")).format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
            String to = ((LocalDate) values.get("toDate")).format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
            return new Export(out.toByteArray(), code + "_" + from + "_" + to + "." + format.toLowerCase(Locale.ROOT), "PDF".equals(format) ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể xuất report " + code, ex);
        }
    }

    private JasperReport compile(String path) {
        try (var stream = new ClassPathResource(path).getInputStream()) {
            return JasperCompileManager.compileReport(stream);
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể compile report " + path, ex);
        }
    }

    public record Export(byte[] bytes, String filename, String contentType) {}
}
