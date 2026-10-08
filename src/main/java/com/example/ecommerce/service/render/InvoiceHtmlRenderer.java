package com.example.ecommerce.service.render;

import com.example.ecommerce.dto.response.InvoiceItemResponse;
import com.example.ecommerce.dto.response.InvoiceResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formats invoice data; monetary values are already calculated by the order service. */
@Component
public class InvoiceHtmlRenderer {
    public String render(InvoiceResponse data, String htmlTemplate) {
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        NumberFormat currencyFormatter = NumberFormat.getInstance(new Locale("vi", "VN"));

        htmlTemplate = htmlTemplate.replace("{{invoiceNumber}}", data.getInvoiceNumber() != null ? data.getInvoiceNumber() : "");
        htmlTemplate = htmlTemplate.replace("{{orderDate}}", data.getOrderDate() != null ? data.getOrderDate().format(dateFormatter) : "");
        htmlTemplate = htmlTemplate.replace("{{approvalDate}}", data.getApprovalDate() != null ? data.getApprovalDate().format(dateFormatter) : "");
        htmlTemplate = htmlTemplate.replace("{{customerName}}", data.getCustomerName() != null ? data.getCustomerName() : "");
        htmlTemplate = htmlTemplate.replace("{{customerEmail}}", data.getCustomerEmail() != null ? data.getCustomerEmail() : "");
        htmlTemplate = htmlTemplate.replace("{{companyName}}", StringUtils.hasText(data.getCompanyName()) ? data.getCompanyName() : "");
        htmlTemplate = htmlTemplate.replace("{{taxCode}}", StringUtils.hasText(data.getTaxCode()) ? "MST: " + data.getTaxCode() : "");
        htmlTemplate = htmlTemplate.replace("{{totalAmount}}", data.getTotalAmount() != null ? currencyFormatter.format(data.getTotalAmount()) : "0");

        return htmlTemplate.replace("{{items}}", renderItems(data, currencyFormatter));
    }

    private String renderItems(InvoiceResponse data, NumberFormat currencyFormatter) {
        StringBuilder itemsHtml = new StringBuilder();
        if (data.getItems() != null) {
            for (InvoiceItemResponse item : data.getItems()) {
                itemsHtml.append("<tr>");
                itemsHtml.append("<td>").append(item.getProductName() != null ? item.getProductName() : "").append("</td>");
                itemsHtml.append("<td align=\"right\">").append(item.getQuantity()).append("</td>");
                itemsHtml.append("<td align=\"right\">").append(item.getUnitPrice() != null ? currencyFormatter.format(item.getUnitPrice()) : "0").append("</td>");
                itemsHtml.append("<td align=\"right\">").append(item.getSubtotal() != null ? currencyFormatter.format(item.getSubtotal()) : "0").append("</td>");
                itemsHtml.append("</tr>");
            }
        }
        return itemsHtml.toString();
    }
}
