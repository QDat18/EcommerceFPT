package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.*;
import com.example.ecommerce.service.render.*;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

class InvoiceResourceCacheTest {
    private InvoiceResponse invoice() {
        return InvoiceResponse.builder().invoiceNumber("ORD-100").orderId(100L)
                .customerName("Nguyễn Văn An").customerEmail("an@example.test").totalAmount(new BigDecimal("45980000"))
                .items(List.of(InvoiceItemResponse.builder().productName("Điện thoại").quantity(2)
                        .unitPrice(new BigDecimal("22990000")).subtotal(new BigDecimal("45980000")).build())).build();
    }
    private String text(byte[] bytes) throws Exception {
        try(PdfReader reader=new PdfReader(bytes)) { return new PdfTextExtractor(reader).getTextFromPage(1); }
    }
    @Test void sharedAssetsPreserveInvoiceTextAcrossConcurrentDocuments() throws Exception {
        InvoicePdfRenderer renderer = new InvoicePdfRenderer(new InvoiceHtmlRenderer());
        String expected=text(renderer.render(invoice()));
        assertThat(expected).contains("Nguyễn Văn An","Điện thoại","45.980.000");
        try(ExecutorService executor=Executors.newFixedThreadPool(4)) {
            var jobs=java.util.stream.IntStream.range(0,12).mapToObj(i->executor.submit(()->text(renderer.render(invoice())))).toList();
            for(var job:jobs) assertThat(job.get(10,TimeUnit.SECONDS)).isEqualTo(expected);
        }
    }
    @Test void compareResourceReloadAndReuseWithEquivalentPdfContents() throws Exception {
        InvoicePdfRenderer renderer = new InvoicePdfRenderer(new InvoiceHtmlRenderer());
        String expected=text(renderer.render(invoice()));
        long before=System.nanoTime();
        for(int i=0;i<20;i++) {
            // Controlled baseline: same renderer with resource reuse disabled, matching the prior implementation.
            ReflectionTestUtils.setField(renderer,"assets",null);
            assertThat(text(renderer.render(invoice()))).isEqualTo(expected);
        }
        long beforeNanos=System.nanoTime()-before;
        long after=System.nanoTime();
        for(int i=0;i<20;i++) assertThat(text(renderer.render(invoice()))).isEqualTo(expected);
        long afterNanos=System.nanoTime()-after;
        Files.createDirectories(Path.of("build/review"));
        Files.writeString(Path.of("build/review/invoice-cache-benchmark.json"),
                "{\"renders\":20,\"reloadResourcesMs\":"+beforeNanos/1_000_000.0+",\"reuseResourcesMs\":"+afterNanos/1_000_000.0+",\"pdfTextEqual\":true}");
    }
}
