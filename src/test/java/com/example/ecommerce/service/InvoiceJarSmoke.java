package com.example.ecommerce.service;

import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.OrderApprovalHistoryRepository;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.impl.InvoiceServiceImpl;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.springframework.core.io.ClassPathResource;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Executable smoke check via Boot PropertiesLauncher without starting Spring or a database. */
public final class InvoiceJarSmoke {
    public static byte[] createPdf() {
        Product product = Product.builder().id(10L).name("Điện thoại").build();
        Order order = Order.builder().id(100L).status(OrderStatus.CONFIRMED).totalAmount(new BigDecimal("100000"))
                .customer(Customer.builder().name("Nguyễn Văn An").email("test@example.com").build()).build();
        order.addOrderItem(OrderItem.builder().product(product).quantity(1)
                .unitPrice(new BigDecimal("100000")).subtotal(new BigDecimal("100000")).build());
        OrderRepository orders = proxy(OrderRepository.class, "findById", Optional.of(order));
        OrderApprovalHistoryRepository history = proxy(OrderApprovalHistoryRepository.class, "findByOrderIdOrderByCreatedAtDesc", List.of());
        InvoiceServiceImpl service = new InvoiceServiceImpl(new com.example.ecommerce.service.render.InvoicePdfRenderer(
                new com.example.ecommerce.service.render.InvoiceHtmlRenderer()), orders, proxy(UserRepository.class, "unused", null), history, null);
        return service.generateInvoicePdf(100L, null, null);
    }

    private static <T> T proxy(Class<T> type, String method, Object result) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, called, args) -> {
            if (called.getName().equals(method)) return result;
            if (called.getName().equals("toString")) return type.getSimpleName();
            throw new UnsupportedOperationException(called.getName());
        }));
    }

    public static void verifyPdf(byte[] bytes) throws Exception {
        try (PdfReader reader = new PdfReader(bytes)) {
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            if (reader.getNumberOfPages() < 1 || !text.contains("Nguyễn Văn An") || !text.contains("Điện thoại")) {
                throw new AssertionError("Invoice PDF lost Vietnamese text: " + text);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        String resourceUrl = new ClassPathResource("templates/invoice-template.html").getURL().toString();
        if (!resourceUrl.contains(".jar")) throw new AssertionError("Expected resources from packaged JAR: " + resourceUrl);
        byte[] pdf = createPdf();
        verifyPdf(pdf);
        System.out.println("PACKAGED_INVOICE_OK bytes=" + pdf.length + " resource=" + resourceUrl);
    }
}
