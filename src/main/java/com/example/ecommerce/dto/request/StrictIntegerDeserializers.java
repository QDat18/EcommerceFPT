package com.example.ecommerce.dto.request;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import java.io.IOException;

/** Prevent truncation of fractional category IDs and display orders. */
public final class StrictIntegerDeserializers {
    private StrictIntegerDeserializers() {}

    public static final class LongValue extends JsonDeserializer<Long> {
        @Override public Long deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) {
                return context.reportInputMismatch(Long.class, "Giá trị phải là số nguyên JSON");
            }
            return parser.getLongValue();
        }
    }

    public static final class IntegerValue extends JsonDeserializer<Integer> {
        @Override public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) {
                return context.reportInputMismatch(Integer.class, "Giá trị phải là số nguyên JSON");
            }
            return parser.getIntValue();
        }
    }
}
