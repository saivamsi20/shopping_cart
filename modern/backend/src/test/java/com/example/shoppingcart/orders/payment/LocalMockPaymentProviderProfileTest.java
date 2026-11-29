package com.example.shoppingcart.orders.payment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class LocalMockPaymentProviderProfileTest {
  @Test
  void localMockIsAvailableOutsideProduction() {
    new ApplicationContextRunner()
        .withUserConfiguration(LocalMockPaymentProvider.class)
        .run(context -> assertThat(context).hasSingleBean(PaymentProvider.class));
  }

  @Test
  void localMockIsNotAvailableInProduction() {
    new ApplicationContextRunner()
        .withUserConfiguration(LocalMockPaymentProvider.class)
        .withPropertyValues("spring.profiles.active=prod")
        .run(context -> assertThat(context).doesNotHaveBean(PaymentProvider.class));
  }

  @Test
  void localMockIsNotAvailableInRazorpayProfile() {
    new ApplicationContextRunner()
        .withUserConfiguration(LocalMockPaymentProvider.class)
        .withPropertyValues("spring.profiles.active=razorpay")
        .run(context -> assertThat(context).doesNotHaveBean(PaymentProvider.class));
  }

  @Test
  void razorpayProviderLoadsInRazorpayProfile() {
    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(RestClientAutoConfiguration.class))
        .withUserConfiguration(RazorpayPaymentProviderConfiguration.class)
        .withInitializer(context ->
            context
                .getBeanFactory()
                .setConversionService(ApplicationConversionService.getSharedInstance()))
        .withPropertyValues(
            "spring.profiles.active=razorpay",
            "app.payment.razorpay.api-base-url=https://api.razorpay.test/v1",
            "app.payment.razorpay.key-id=rzp_test_key",
            "app.payment.razorpay.key-secret=test-key-secret",
            "app.payment.razorpay.callback-url=http://localhost:8080/api/payments/razorpay/return")
        .run(context ->
            assertThat(context)
                .hasSingleBean(PaymentProvider.class)
                .hasSingleBean(RazorpayPaymentProvider.class));
  }

  @Test
  void razorpayControllersAreExcludedFromTheDefaultProfile() {
    new ApplicationContextRunner()
        .withUserConfiguration(RazorpayPaymentWebConfiguration.class)
        .run(context -> {
          assertThat(context)
              .doesNotHaveBean(RazorpayPaymentCallbackController.class)
              .doesNotHaveBean(RazorpayPaymentWebhookController.class)
              .doesNotHaveBean(RazorpayPaymentExceptionHandler.class);
        });
  }

  @Configuration(proxyBeanMethods = false)
  @Import({
    RazorpayPaymentCallbackController.class,
    RazorpayPaymentWebhookController.class,
    RazorpayPaymentExceptionHandler.class
  })
  private static class RazorpayPaymentWebConfiguration {}

  @Configuration(proxyBeanMethods = false)
  @Import({RazorpayPaymentConfiguration.class, RazorpayPaymentProvider.class})
  private static class RazorpayPaymentProviderConfiguration {}
}
