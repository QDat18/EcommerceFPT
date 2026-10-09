package com.example.ecommerce.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.text.Normalizer;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductSearchNormalizationTest {
    @ParameterizedTest
    @CsvSource({"ÁO,ao", "sơ mi,so mi", "ĐẦM,dam", "quần jeans,quan jeans", "iPhone,iphone"})
    void normalizesKeyword(String keyword, String expected) {
        assertEquals(expected, ProductSpecification.normalizeKeyword(keyword));
    }

    @Test
    void normalizesDecomposedAccentsAndWhitespace() {
        String decomposed = Normalizer.normalize("  Áo sơ mi ĐỎ  ", Normalizer.Form.NFD);
        assertEquals("ao so mi do", ProductSpecification.normalizeKeyword(decomposed));
    }

    @Test
    void databaseMappingCoversEveryVietnameseLetter() {
        assertEquals(ProductSpecification.VIETNAMESE_ACCENTS.length(), ProductSpecification.ASCII_LETTERS.length());
        assertEquals(ProductSpecification.ASCII_LETTERS,
                ProductSpecification.normalizeKeyword(ProductSpecification.VIETNAMESE_ACCENTS));
    }
}
