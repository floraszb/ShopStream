package com.shopstream.cart.controller;
import com.shopstream.cart.dto.CartItemRequest;
import com.shopstream.cart.dto.OrderReceipt;
import com.shopstream.cart.model.Cart;
import com.shopstream.cart.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/carts")
public class CartController {
  private final CartService service;
  public CartController(CartService service) { this.service = service; }
  @GetMapping("/{userId}") public Cart get(@PathVariable String userId) { return service.get(userId); }
  @PostMapping("/{userId}/items") @ResponseStatus(HttpStatus.OK)
  public Cart add(@PathVariable String userId, @Valid @RequestBody CartItemRequest request) { return service.add(userId, request); }
  @PutMapping("/{userId}/items/{productId}") public Cart setQuantity(@PathVariable String userId, @PathVariable Long productId, @RequestParam int quantity) { return service.setQuantity(userId, productId, quantity); }
  @DeleteMapping("/{userId}/items/{productId}") public Cart remove(@PathVariable String userId, @PathVariable Long productId) { return service.removeItem(userId, productId); }
  @DeleteMapping("/{userId}") @ResponseStatus(HttpStatus.NO_CONTENT) public void clear(@PathVariable String userId) { service.clear(userId); }
  @PostMapping("/{userId}/checkout") public OrderReceipt checkout(@PathVariable String userId) { return service.checkout(userId); }
}
