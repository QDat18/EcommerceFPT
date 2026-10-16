package com.example.ecommerce.service;

import com.example.ecommerce.dto.ImportResultDto;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Iterator;

@Service
@RequiredArgsConstructor
public class ProductImportService {
    private static final int BATCH_SIZE = 2000;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CategoryService categoryService;
    private final CategoryManagerService categoryManagers;
    private final ProductAuditService productAuditService;

    @Transactional
    public ImportResultDto importProductsFromCsv(MultipartFile file, String username, Long categoryId) {
        if (file == null || file.isEmpty()) {
            throw new DataConstraintException("File CSV khong duoc de trong.");
        }

        User actor = userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Khong tim thay tai khoan dang nhap."));
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.PRODUCT_OWNER) {
            throw new AccessDeniedException("Tai khoan khong co quyen nhap san pham.");
        }
        Category category = categoryService.requireAssignable(categoryId);
        if(actor.getRole()==Role.PRODUCT_OWNER&&!categoryManagers.manages(actor.getId(),categoryId))throw new AccessDeniedException("Danh mục không thuộc phạm vi quản lý của bạn.");
        User owner = actor.getRole() == Role.PRODUCT_OWNER ? actor : null;

        int total = 0;
        int success = 0;
        int failed = 0;
        List<Product> batch = new ArrayList<>(BATCH_SIZE);
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).build().parse(reader)) {
            Iterator<CSVRecord> records = parser.iterator();
            if (!records.hasNext() || !hasExpectedHeader(records.next())) {
                throw new DataConstraintException("Header CSV phai la name,price,stock,status.");
            }

            while (records.hasNext()) {
                CSVRecord record = records.next();
                total++;
                if (record.size() != 4) {
                    failed++;
                    continue;
                }
                try {
                    String name = record.get(0).trim();
                    BigDecimal price = new BigDecimal(record.get(1).trim());
                    int stock = Integer.parseInt(record.get(2).trim());
                    String status = record.get(3).trim().isEmpty() ? "ACTIVE" : record.get(3).trim();
                    if (name.isEmpty() || name.length() > 255 || price.signum() <= 0
                            || price.scale() > 2 || price.precision() - price.scale() > 17
                            || stock < 0 || !java.util.Set.of("ACTIVE", "INACTIVE").contains(status)) {
                        failed++;
                        continue;
                    }

                    Product product = new Product();
                    product.setName(name);
                    product.setCategory(category);
                    product.setPrice(price);
                    product.setStock(stock);
                    product.setStatus(status);
                    product.setOwner(owner);
                    batch.add(product);
                    success++;
                    if (batch.size() >= BATCH_SIZE) {
                        List<Product> savedBatch = productRepository.saveAll(batch);
                        if (productAuditService != null) {
                            for (Product p : savedBatch) {
                                productAuditService.logImport(p, username);
                            }
                        }
                        batch.clear();
                    }
                } catch (NumberFormatException e) {
                    failed++;
                }
            }
            if (!batch.isEmpty()) {
                List<Product> savedBatch = productRepository.saveAll(batch);
                if (productAuditService != null) {
                    for (Product p : savedBatch) {
                        productAuditService.logImport(p, username);
                    }
                }
            }
        } catch (UncheckedIOException e) {
            throw new DataConstraintException("Cu phap CSV khong hop le.");
        } catch (IOException e) {
            throw new UncheckedIOException("Khong the doc file CSV.", e);
        }
        return new ImportResultDto(total, success, failed);
    }

    private boolean hasExpectedHeader(CSVRecord header) {
        return header.size() == 4
                && header.get(0).replaceFirst("^\uFEFF", "").equals("name")
                && header.get(1).equals("price")
                && header.get(2).equals("stock")
                && header.get(3).equals("status");
    }
}
