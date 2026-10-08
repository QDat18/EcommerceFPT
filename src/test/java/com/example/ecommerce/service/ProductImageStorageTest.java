package com.example.ecommerce.service;

import com.example.ecommerce.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductImageStorageTest {
    @TempDir Path directory;
    private final CloudinaryImageClient cloud = mock(CloudinaryImageClient.class);

    private byte[] png() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);
        return output.toByteArray();
    }

    @Test void uploadsValidatedBytesWithoutTrustingOriginalFilename() throws Exception {
        var storage = new ProductImageStorage(directory.toString(), cloud);
        byte[] bytes = png();
        when(cloud.upload(any(), eq(".png"))).thenReturn(new CloudinaryImageClient.UploadedImage("https://res.cloudinary.com/demo/test.png", "test"));
        var uploaded = storage.store(new MockMultipartFile("image", "../../evil.html", "text/html", bytes));
        assertThat(uploaded.url()).startsWith("https://res.cloudinary.com/");
        verify(cloud).upload(eq(bytes), eq(".png"));
        try (var files = Files.list(directory)) { assertThat(files.count()).isZero(); }
    }

    @Test void acceptsExactlyFiveMiB() throws Exception {
        var storage = new ProductImageStorage(directory.toString(), cloud);
        byte[] bytes = Arrays.copyOf(png(), (int) ProductImageStorage.MAX_BYTES);
        when(cloud.upload(any(), eq(".png"))).thenReturn(new CloudinaryImageClient.UploadedImage("https://res.cloudinary.com/demo/test.png", "test"));
        assertThat(storage.store(new MockMultipartFile("image", "photo.png", "image/png", bytes)).url()).endsWith(".png");
    }

    @Test void rejectsOneByteOverLimitWithoutWritingFile() throws Exception {
        var storage = new ProductImageStorage(directory.toString(), cloud);
        assertThatThrownBy(() -> storage.store(new MockMultipartFile("image", new byte[(int) ProductImageStorage.MAX_BYTES + 1])))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(413);
                    assertThat(ex.getCode()).isEqualTo("IMAGE_TOO_LARGE");
                });
        try (var files = Files.list(directory)) { assertThat(files.count()).isZero(); }
        verifyNoInteractions(cloud);
    }

    @Test void rejectsDisguisedTextAndEmptyFiles() {
        var storage = new ProductImageStorage(directory.toString(), cloud);
        assertThatThrownBy(() -> storage.store(new MockMultipartFile("image", "photo.png", "image/png", "<script>alert(1)</script>".getBytes())))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> assertThat(ex.getCode()).isEqualTo("INVALID_IMAGE"));
        assertThatThrownBy(() -> storage.store(new MockMultipartFile("image", new byte[0])))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(cloud);
    }

    @Test void rejectsPathTraversal() {
        var storage = new ProductImageStorage(directory.toString(), cloud);
        assertThatThrownBy(() -> storage.load("../../.env"))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(404));
    }
}
