package com.example.shoppingcart.catalog;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;

class CatalogImageValidationTest {
  @Test
  void rejectsFileContentThatIsNotAnImageBeforeWritingToStorage() {
    ProductRepository products = mock(ProductRepository.class);
    LocalProductImageStorage storage = mock(LocalProductImageStorage.class);
    UUID productId = UUID.randomUUID();
    when(products.existsById(productId)).thenReturn(true);
    CatalogImageService service =
        new CatalogImageService(
            products,
            mock(CategoryRepository.class),
            mock(ProductImageRepository.class),
            storage,
            mock(PlatformTransactionManager.class));
    MockMultipartFile file =
        new MockMultipartFile("file", "not-an-image.png", "image/png", "not an image".getBytes());

    assertThrows(
        CatalogValidationException.class,
        () -> service.upload(productId, file, "Product image", 0));
    verify(storage, never())
        .store(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyString());
  }

  @Test
  void rejectsDeclaredImageTypeThatDoesNotMatchTheFileSignature() {
    ProductRepository products = mock(ProductRepository.class);
    LocalProductImageStorage storage = mock(LocalProductImageStorage.class);
    UUID productId = UUID.randomUUID();
    when(products.existsById(productId)).thenReturn(true);
    CatalogImageService service =
        new CatalogImageService(
            products,
            mock(CategoryRepository.class),
            mock(ProductImageRepository.class),
            storage,
            mock(PlatformTransactionManager.class));
    byte[] pngHeader = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a};
    MockMultipartFile file = new MockMultipartFile("file", "image.jpg", "image/jpeg", pngHeader);

    assertThrows(
        CatalogValidationException.class,
        () -> service.upload(productId, file, "Product image", 0));
    verify(storage, never())
        .store(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyString());
  }
}
