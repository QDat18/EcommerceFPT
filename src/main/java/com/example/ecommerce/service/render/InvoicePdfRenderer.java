package com.example.ecommerce.service.render;

import com.example.ecommerce.dto.response.InvoiceResponse;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontProvider;
import com.lowagie.text.Image;
import com.lowagie.text.html.simpleparser.HTMLWorker;
import com.lowagie.text.html.simpleparser.StyleSheet;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class InvoicePdfRenderer {
    private final InvoiceHtmlRenderer htmlRenderer;
    private volatile InvoiceAssets assets;

    public byte[] render(InvoiceResponse data) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();
            InvoiceAssets resources = cachedAssets();
            parseHtml(document, resources.font(), htmlRenderer.render(data, resources.template()));
            addStamp(document, resources.stamp());
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Lỗi sinh file PDF hóa đơn bằng HTML: {}", e.getMessage(), e);
            throw new RuntimeException("Không thể tạo file PDF hóa đơn: " + e.getMessage(), e);
        }
    }

    private byte[] readResource(String path) throws IOException {
        try (var stream = new ClassPathResource(path).getInputStream()) {
            return stream.readAllBytes();
        }
    }

    private InvoiceAssets cachedAssets() throws IOException, DocumentException {
        InvoiceAssets resources = assets;
        if (resources != null) return resources;
        synchronized (this) {
            if (assets == null) {
                BaseFont font = BaseFont.createFont("arial.ttf", BaseFont.IDENTITY_H, true, false,
                        readResource("fonts/arial.ttf"), null);
                String template = new String(readResource("templates/invoice-template.html"), StandardCharsets.UTF_8);
                byte[] stamp = null;
                try { stamp = readResource("stamp.jpg"); }
                catch (IOException error) { log.warn("Không thể tải ảnh con dấu đỏ: {}", error.getMessage()); }
                assets = new InvoiceAssets(template, font, stamp);
            }
            return assets;
        }
    }

    private void parseHtml(Document document, BaseFont baseFont, String htmlTemplate) throws IOException {
        StyleSheet styles = new StyleSheet();
        styles.loadTagStyle("body", "face", "Arial");
        styles.loadTagStyle("body", "encoding", BaseFont.IDENTITY_H);

        HTMLWorker worker = new HTMLWorker(document);
        worker.setStyleSheet(styles);
        FontProvider fontProvider = new FontProvider() {
            @Override
            public boolean isRegistered(String fontName) { return true; }

            @Override
            public Font getFont(String name, String encoding, boolean embedded,
                    float size, int style, Color color) {
                return new Font(baseFont, size, style, color);
            }
        };
        worker.setInterfaceProps(Map.of("font_factory", fontProvider));
        worker.parse(new StringReader(htmlTemplate));
    }

    private void addStamp(Document document, byte[] stampBytes) {
        if (stampBytes == null) return;
        try {
            // Image/Document/PdfWriter are mutable and remain private to each render.
            Image stamp = Image.getInstance(stampBytes);
            stamp.scaleToFit(120, 120);
            stamp.setAbsolutePosition(350, document.bottom() + 10);
            document.add(stamp);
        } catch (Exception e) {
            log.warn("Không thể tải ảnh con dấu đỏ: {}", e.getMessage());
        }
    }
    private record InvoiceAssets(String template, BaseFont font, byte[] stamp) {}
}
