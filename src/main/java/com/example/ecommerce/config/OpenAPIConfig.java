package com.example.ecommerce.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
public class OpenAPIConfig {
    @Bean
    public OpenAPI customOpenAPI(){
        final String securituSchemeName = "bearerAuth";
        return new OpenAPI().info(new Info().title("E-commerce API Documentation").version("1.0.0").description("Tai lieu API he thong Backend"))
                .addSecurityItem(new SecurityRequirement().addList(securituSchemeName))
                .components(new Components().addSecuritySchemes(securituSchemeName, new SecurityScheme().name(securituSchemeName).type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
