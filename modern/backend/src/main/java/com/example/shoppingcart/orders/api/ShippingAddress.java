package com.example.shoppingcart.orders.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ShippingAddress(
    @NotBlank @Size(max = 120) String recipient,
    @NotBlank @Size(max = 200) String addressLine1,
    @Size(max = 200) String addressLine2,
    @NotBlank @Size(max = 120) String city,
    @NotBlank @Size(max = 120) String region,
    @NotBlank @Size(max = 32) String postalCode,
    @NotBlank @Pattern(regexp = "[A-Za-z]{2}") String countryCode) {}
