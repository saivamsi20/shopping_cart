package com.example.shoppingcart.catalog;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalProductImageStorageTest {
  @TempDir Path temporaryDirectory;

  @Test
  void writesImagesUnderGeneratedProductStorageKeys() {
    LocalProductImageStorage storage = new LocalProductImageStorage(temporaryDirectory.toString());
    UUID productId = UUID.randomUUID();
    byte[] image = new byte[] {1, 2, 3};

    String storageKey = storage.store(productId, image, "image/png");

    assertTrue(storageKey.startsWith("products/" + productId + "/"));
    assertArrayEquals(image, storage.read(storageKey).orElseThrow());
  }

  @Test
  void refusesStorageKeysThatEscapeTheConfiguredDirectory() {
    LocalProductImageStorage storage = new LocalProductImageStorage(temporaryDirectory.toString());

    assertThrows(ProductImageStorageException.class, () -> storage.read("../outside.png"));
  }
}
