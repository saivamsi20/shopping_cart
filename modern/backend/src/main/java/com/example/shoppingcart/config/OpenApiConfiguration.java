package com.example.shoppingcart.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
    info =
        @Info(
            title = "Shopping Cart API",
            version = "v1",
            description = "REST API for the modern shopping cart application"))
public class OpenApiConfiguration {}
