package com.example.ecommerce.service;

import com.cloudinary.Cloudinary;
import com.example.ecommerce.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Component
public class CloudinaryImageClient {
    public record UploadedImage(String url, String publicId) {}

    private final Cloudinary cloudinary;
    private final String folder;

    @org.springframework.beans.factory.annotation.Autowired
    public CloudinaryImageClient(
            @Value("${app.cloudinary.cloud-name:}") String cloudName,
            @Value("${app.cloudinary.api-key:}") String apiKey,
            @Value("${app.cloudinary.api-secret:}") String apiSecret,
            @Value("${app.cloudinary.folder:ecommerce/products}") String folder) {
        this.folder = folder;
        this.cloudinary = StringUtils.hasText(cloudName) && StringUtils.hasText(apiKey) && StringUtils.hasText(apiSecret)
                ? new Cloudinary(Map.of("cloud_name", cloudName, "api_key", apiKey, "api_secret", apiSecret,
                        "secure", true, "timeout", 30)) : null;
    }

    // Separate constructor for tests: no real Cloudinary requests are made by the test suite.
    CloudinaryImageClient(Cloudinary cloudinary, String folder) {
        this.cloudinary = cloudinary;
        this.folder = folder;
    }

    public UploadedImage upload(byte[] bytes, String extension) {
        if (cloudinary == null) {
            throw new BusinessRuleException(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_STORAGE_NOT_CONFIGURED",
                    "Chưa cấu hình CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY và CLOUDINARY_API_SECRET.");
        }
        String publicId = folder + "/" + UUID.randomUUID();
        try {
            Map<?, ?> result = cloudinary.uploader().upload(bytes, Map.of(
                    "resource_type", "image", "public_id", publicId, "overwrite", false,
                    "filename", "product" + extension));
            Object secureUrl = result.get("secure_url");
            if (!(secureUrl instanceof String url) || !url.startsWith("https://") || url.length() > 2048) {
                delete(publicId);
                throw uploadFailure();
            }
            return new UploadedImage(url, publicId);
        } catch (IOException | RuntimeException failure) {
            // Do not expose provider messages, credentials or the signed request in API/logs.
            String providerMessage = failure.getMessage();
            if (providerMessage != null && providerMessage.contains("missing permissions")) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Cloudinary product image upload denied: API credentials lack required permissions");
                throw new BusinessRuleException(HttpStatus.BAD_GATEWAY, "IMAGE_STORAGE_ERROR",
                        "Cloudinary từ chối upload: API key chưa có quyền tạo ảnh (create). Vui lòng kiểm tra quyền API key.");
            }
            throw uploadFailure();
        }
    }

    public void delete(String publicId) {
        if (cloudinary == null || publicId == null) return;
        try {
            cloudinary.uploader().destroy(publicId, Map.of("resource_type", "image", "invalidate", true));
        } catch (IOException | RuntimeException failure) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Cannot clean up newly uploaded product image {}", publicId);
        }
    }

    private BusinessRuleException uploadFailure() {
        return new BusinessRuleException(HttpStatus.BAD_GATEWAY, "IMAGE_STORAGE_ERROR", "Không thể upload ảnh lên Cloudinary. Vui lòng thử lại.");
    }
}
