package com.example.ecommerce.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.example.ecommerce.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CloudinaryImageClientTest {
    @Test void missingProviderPermissionsHaveActionableSanitizedMessage() throws Exception {
        Cloudinary sdk = mock(Cloudinary.class);
        Uploader uploader = mock(Uploader.class);
        when(sdk.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), anyMap())).thenThrow(new RuntimeException("secret Request forbidden due to missing permissions (actions=[create])"));
        assertThatThrownBy(() -> new CloudinaryImageClient(sdk, "ecommerce/products").upload(new byte[]{1}, ".png"))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(502);
                    assertThat(ex.getCode()).isEqualTo("IMAGE_STORAGE_ERROR");
                    assertThat(ex.getMessage()).contains("create").doesNotContain("secret");
                });
    }
    @Test void missingConfigurationFailsOnlyWhenUploading() {
        var client = new CloudinaryImageClient("", "", "", "ecommerce/products");
        assertThatThrownBy(() -> client.upload(new byte[]{1}, ".png"))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo("IMAGE_STORAGE_NOT_CONFIGURED");
                    assertThat(ex.getStatus().value()).isEqualTo(503);
                });
    }

    @Test void uploadsWithUniquePublicIdAndHttpsResponse() throws Exception {
        Cloudinary sdk = mock(Cloudinary.class);
        Uploader uploader = mock(Uploader.class);
        when(sdk.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of("secure_url", "https://res.cloudinary.com/demo/test.png"));
        var uploaded = new CloudinaryImageClient(sdk, "ecommerce/products").upload(new byte[]{1}, ".png");
        assertThat(uploaded.url()).isEqualTo("https://res.cloudinary.com/demo/test.png");
        assertThat(uploaded.publicId()).startsWith("ecommerce/products/");
        ArgumentCaptor<Map> options = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(), options.capture());
        assertThat(options.getValue().get("public_id")).isEqualTo(uploaded.publicId());
        assertThat(options.getValue().get("overwrite")).isEqualTo(false);
        new CloudinaryImageClient(sdk, "ecommerce/products").delete(uploaded.publicId());
        verify(uploader).destroy(eq(uploaded.publicId()), eq(Map.of("resource_type", "image", "invalidate", true)));
    }

    @Test void providerErrorIsSanitized() throws Exception {
        Cloudinary sdk = mock(Cloudinary.class);
        Uploader uploader = mock(Uploader.class);
        when(sdk.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), anyMap())).thenThrow(new IOException("secret signed request"));
        assertThatThrownBy(() -> new CloudinaryImageClient(sdk, "ecommerce/products").upload(new byte[]{1}, ".png"))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.getStatus().value()).isEqualTo(502);
                    assertThat(ex.getMessage()).doesNotContain("secret");
                });
    }
}
