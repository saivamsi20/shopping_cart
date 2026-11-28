package com.example.shoppingcart.catalog;

import com.example.shoppingcart.catalog.api.ProductImageResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CatalogImageService {
  private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
  private static final Logger LOGGER = Logger.getLogger(CatalogImageService.class.getName());

  private final ProductRepository productRepository;
  private final CategoryRepository categoryRepository;
  private final ProductImageRepository imageRepository;
  private final LocalProductImageStorage storage;
  private final TransactionTemplate transactionTemplate;

  public CatalogImageService(
      ProductRepository productRepository,
      CategoryRepository categoryRepository,
      ProductImageRepository imageRepository,
      LocalProductImageStorage storage,
      PlatformTransactionManager transactionManager) {
    this.productRepository = productRepository;
    this.categoryRepository = categoryRepository;
    this.imageRepository = imageRepository;
    this.storage = storage;
    transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public ProductImageResponse upload(
      UUID productId, MultipartFile file, String altText, int displayOrder) {
    if (altText == null || altText.isBlank() || altText.length() > 240 || displayOrder < 0) {
      throw new CatalogValidationException("Image alt text or display order is invalid.");
    }
    if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
      throw new CatalogValidationException("Image must be between 1 byte and 5 MB.");
    }
    if (!productRepository.existsById(productId)) {
      throw new CatalogNotFoundException();
    }

    byte[] content;
    try {
      content = file.getBytes();
    } catch (IOException exception) {
      throw new ProductImageStorageException(exception);
    }
    if (content.length == 0 || content.length > MAX_IMAGE_BYTES) {
      throw new CatalogValidationException("Image must be between 1 byte and 5 MB.");
    }
    String contentType = detectContentType(content);
    String declaredContentType = file.getContentType();
    String normalizedDeclaredType =
        declaredContentType == null
            ? null
            : declaredContentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
    if (normalizedDeclaredType != null
        && !normalizedDeclaredType.equals("application/octet-stream")
        && !normalizedDeclaredType.equals(contentType)) {
      throw new CatalogValidationException("Image content does not match its declared type.");
    }

    String storageKey = storage.store(productId, content, contentType);
    try {
      return transactionTemplate.execute(status -> {
        ProductEntity product =
            productRepository.findById(productId).orElseThrow(CatalogNotFoundException::new);
        ProductImageEntity image =
            imageRepository.saveAndFlush(
                new ProductImageEntity(
                    product, storageKey, contentType, altText.trim(), displayOrder));
        return toResponse(image);
      });
    } catch (DataIntegrityViolationException exception) {
      cleanupStoredFile(storageKey, exception);
      throw new CatalogConflictException(exception);
    } catch (RuntimeException exception) {
      cleanupStoredFile(storageKey, exception);
      throw exception;
    }
  }

  @Transactional(readOnly = true)
  public ImageContent readPublic(UUID imageId) {
    ProductImageEntity image =
        imageRepository
            .findByIdAndProduct_Status(imageId, ProductStatus.ACTIVE)
            .filter(value ->
                value.getProduct().getCategory() == null
                    || categoryRepository
                        .findById(value.getProduct().getCategory().getId())
                        .map(CategoryEntity::isActive)
                        .orElse(false))
            .orElseThrow(CatalogNotFoundException::new);
    if (!isSupportedContentType(image.getContentType())) {
      throw new ProductImageStorageException();
    }
    byte[] content = storage.read(image.getStorageKey()).orElseThrow(CatalogNotFoundException::new);
    return new ImageContent(image.getContentType(), content);
  }

  public void delete(UUID productId, UUID imageId) {
    String storageKey =
        transactionTemplate.execute(status -> {
          ProductImageEntity image =
              imageRepository
                  .findByIdAndProduct_Id(imageId, productId)
                  .orElseThrow(CatalogNotFoundException::new);
          String key = image.getStorageKey();
          imageRepository.delete(image);
          imageRepository.flush();
          return key;
        });
    if (storageKey == null) {
      throw new CatalogNotFoundException();
    }
    try {
      storage.delete(storageKey);
    } catch (ProductImageStorageException exception) {
      LOGGER.warning(
          "Product image metadata was removed but its stored file could not be deleted.");
    }
  }

  private static String detectContentType(byte[] content) {
    if (content.length >= 8
        && content[0] == (byte) 0x89
        && content[1] == 'P'
        && content[2] == 'N'
        && content[3] == 'G'
        && content[4] == 0x0d
        && content[5] == 0x0a
        && content[6] == 0x1a
        && content[7] == 0x0a) {
      return "image/png";
    }
    if (content.length >= 3
        && content[0] == (byte) 0xff
        && content[1] == (byte) 0xd8
        && content[2] == (byte) 0xff) {
      return "image/jpeg";
    }
    if (content.length >= 12
        && Arrays.equals(Arrays.copyOfRange(content, 0, 4), new byte[] {'R', 'I', 'F', 'F'})
        && Arrays.equals(Arrays.copyOfRange(content, 8, 12), new byte[] {'W', 'E', 'B', 'P'})) {
      return "image/webp";
    }
    throw new CatalogValidationException("Only JPEG, PNG, and WebP images are accepted.");
  }

  private static boolean isSupportedContentType(String contentType) {
    return "image/jpeg".equals(contentType)
        || "image/png".equals(contentType)
        || "image/webp".equals(contentType);
  }

  private void cleanupStoredFile(String storageKey, RuntimeException originalFailure) {
    try {
      storage.delete(storageKey);
    } catch (ProductImageStorageException cleanupFailure) {
      originalFailure.addSuppressed(cleanupFailure);
    }
  }

  private static ProductImageResponse toResponse(ProductImageEntity image) {
    return new ProductImageResponse(
        image.getId(),
        "/api/catalog/images/" + image.getId(),
        image.getAltText(),
        image.getContentType(),
        image.getDisplayOrder());
  }

  public record ImageContent(String contentType, byte[] bytes) {}
}
