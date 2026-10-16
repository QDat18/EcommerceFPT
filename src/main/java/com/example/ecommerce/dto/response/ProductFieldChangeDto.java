package com.example.ecommerce.dto.response;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductFieldChangeDto {
    private String field;
    private String fieldLabel;
    private Object oldValue;
    private Object newValue;
    private Object rawOldValue;
    private Object rawNewValue;
}
