package com.example.ecommerce.service;

import com.example.ecommerce.dto.ImportResultDto;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.repository.ProductRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductImportService {
    private final ProductRepository productRepository;
    private static final int BATCH_SIZE = 2000;
    @Transactional
    public ImportResultDto importProductsFromCsv(MultipartFile file){
        int total = 0;
        int success = 0;
        int failed = 0;
        List<Product> batchList = new ArrayList<>(BATCH_SIZE);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), "UTF-8"), 8192 * 4)) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                total++;
                String[] data = line.split(",");
                try {
                    if (data.length < 3) {
                        failed++;
                        continue;
                    }
                    String name = data[0].trim();
                    BigDecimal price = new BigDecimal(data[1].trim());
                    int stock = Integer.parseInt(data[2].trim());
                    String statusStr = (data.length > 3 && !data[3].trim().isEmpty()) ? data[3].trim() : "ACTIVE";
                    if (name.isEmpty() || price.compareTo(BigDecimal.ZERO) <= 0 || stock < 0) {
                        failed++;
                        continue;
                    }
                    Product product = new Product();
                    product.setName(name);
                    product.setPrice(price);
                    product.setStock(stock);
                    product.setStatus(statusStr);
                    LocalDateTime now = LocalDateTime.now();
                    product.setCreatedAt(now);
                    product.setUpdatedAt(now);
                    batchList.add(product);
                    success++;
                    if (batchList.size() >= BATCH_SIZE) {
                        productRepository.saveAll(batchList);
                        batchList.clear();
                    }
                } catch (Exception e) {
                    failed++;
                }
            }
            if (!batchList.isEmpty()) {
                productRepository.saveAll(batchList);
            }
        } catch (Exception e) {
            log.error("Loi doc file CSV: {}", e.getMessage());
        }
        return new ImportResultDto(total, success, failed);
    }
}