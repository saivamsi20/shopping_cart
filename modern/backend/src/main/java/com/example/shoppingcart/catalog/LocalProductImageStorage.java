package com.example.shoppingcart.catalog;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LocalProductImageStorage {
  private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

  private final Path root;

  public LocalProductImageStorage(@Value("${app.catalog.image-storage-path}") String storagePath) {
    root = Path.of(storagePath).toAbsolutePath().normalize();
  }

  public String store(UUID productId, byte[] content, String contentType) {
    String extension = extensionFor(contentType);
    String key = "products/" + productId + "/" + UUID.randomUUID() + extension;
    Path destination = resolve(key);
    Path temporary = null;
    try {
      Files.createDirectories(destination.getParent());
      temporary = Files.createTempFile(destination.getParent(), ".upload-", ".tmp");
      Files.write(temporary, content, StandardOpenOption.TRUNCATE_EXISTING);
      try {
        Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException exception) {
        Files.move(temporary, destination);
      }
      return key;
    } catch (IOException exception) {
      throw new ProductImageStorageException(exception);
    } finally {
      if (temporary != null) {
        try {
          Files.deleteIfExists(temporary);
        } catch (IOException ignored) {
          // A temporary image is not exposed or referenced by the database.
        }
      }
    }
  }

  public Optional<byte[]> read(String storageKey) {
    Path file = resolve(storageKey);
    if (Files.notExists(file)) {
      return Optional.empty();
    }
    try {
      long size = Files.size(file);
      if (size > MAX_IMAGE_BYTES) {
        throw new ProductImageStorageException();
      }
      return Optional.of(Files.readAllBytes(file));
    } catch (IOException exception) {
      throw new ProductImageStorageException(exception);
    }
  }

  public void delete(String storageKey) {
    try {
      Files.deleteIfExists(resolve(storageKey));
    } catch (IOException exception) {
      throw new ProductImageStorageException(exception);
    }
  }

  private Path resolve(String storageKey) {
    Path key = Path.of(storageKey);
    if (key.isAbsolute()) {
      throw new ProductImageStorageException();
    }
    Path resolved = root.resolve(key).normalize();
    if (!resolved.startsWith(root)) {
      throw new ProductImageStorageException();
    }
    return resolved;
  }

  private static String extensionFor(String contentType) {
    return switch (contentType) {
      case "image/jpeg" -> ".jpg";
      case "image/png" -> ".png";
      case "image/webp" -> ".webp";
      default -> throw new ProductImageStorageException();
    };
  }
}
