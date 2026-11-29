package com.example.shoppingcart.orders.payment;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@Profile("prod | razorpay")
public class RazorpayPaymentConfiguration {
  @Bean
  RestClient razorpayRestClient(
      RestClient.Builder builder,
      @Value("${app.payment.razorpay.api-base-url}") String apiBaseUrl,
      @Value("${app.payment.razorpay.key-id}") String keyId,
      @Value("${app.payment.razorpay.key-secret}") String keySecret) {
    HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(Duration.ofSeconds(15));

    return builder
        .baseUrl(apiBaseUrl)
        .requestFactory(requestFactory)
        .defaultHeaders(headers -> headers.setBasicAuth(keyId, keySecret))
        .build();
  }
}
