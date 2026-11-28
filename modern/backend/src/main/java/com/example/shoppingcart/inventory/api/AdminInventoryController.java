package com.example.shoppingcart.inventory.api;

import com.example.shoppingcart.inventory.InventoryService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/products/{productId}/inventory")
public class AdminInventoryController {
  private final InventoryService inventoryService;

  public AdminInventoryController(InventoryService inventoryService) {
    this.inventoryService = inventoryService;
  }

  @GetMapping
  public InventoryResponse getInventory(@PathVariable UUID productId) {
    return InventoryResponse.from(inventoryService.getInventory(productId));
  }

  @PutMapping
  public InventoryResponse setInventory(
      @PathVariable UUID productId, @Valid @RequestBody InventoryUpdateRequest request) {
    return InventoryResponse.from(
        inventoryService.setQuantityOnHand(productId, request.quantityOnHand()));
  }
}
