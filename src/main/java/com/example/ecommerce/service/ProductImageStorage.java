package com.example.ecommerce.service;

import com.example.ecommerce.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;

@Service
public class ProductImageStorage {
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    private final Path directory;
    private final CloudinaryImageClient cloudinary;

    public ProductImageStorage(@Value("${app.product-images.directory:uploads/products}") String directory,
                               CloudinaryImageClient cloudinary) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.cloudinary = cloudinary;
    }

    public CloudinaryImageClient.UploadedImage store(MultipartFile file) {
        if (file.isEmpty()) throw invalidImage();
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessRuleException(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "Ảnh sản phẩm không được vượt quá 5 MB.");
        }
        try {
            byte[] bytes;
            try (var input = file.getInputStream()) {
                bytes = input.readNBytes((int) MAX_BYTES + 1);
            }
            if (bytes.length > MAX_BYTES) {
                throw new BusinessRuleException(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "Ảnh sản phẩm không được vượt quá 5 MB.");
            }
            String extension = imageExtension(bytes);
            return cloudinary.upload(bytes, extension);
        } catch (IOException failure) {
            throw new BusinessRuleException(HttpStatus.INTERNAL_SERVER_ERROR, "IMAGE_STORAGE_ERROR", "Không thể lưu ảnh sản phẩm.");
        }
    }

    private String imageExtension(byte[] bytes) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalidImage();
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                String format = reader.getFormatName();
                String extension;
                if ("JPEG".equalsIgnoreCase(format)) extension = ".jpg";
                else if ("PNG".equalsIgnoreCase(format)) extension = ".png";
                else throw invalidImage();
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels < 1 || pixels > 25_000_000L) throw invalidImage();
                // Decode once to reject corrupt files, with bounded size and pixel count.
                if (reader.read(0) == null) throw invalidImage();
                return extension;
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException failure) {
            throw invalidImage();
        }
    }

    public Resource load(String filename) {
        if (!filename.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png)")) {
            throw new BusinessRuleException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Không tìm thấy ảnh sản phẩm.");
        }
        Path target = directory.resolve(filename);
        if (!Files.isRegularFile(target)) {
            throw new BusinessRuleException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "Không tìm thấy ảnh sản phẩm.");
        }
        return new FileSystemResource(target);
    }

    public void delete(CloudinaryImageClient.UploadedImage image) {
        if (image != null) cloudinary.delete(image.publicId());
    }

    private BusinessRuleException invalidImage() {
        return new BusinessRuleException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "File phải là ảnh JPEG hoặc PNG hợp lệ, tối đa 25 triệu điểm ảnh.");
    }
}
