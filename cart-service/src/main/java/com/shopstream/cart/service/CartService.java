package com.shopstream.cart.service;
import com.shopstream.cart.client.OrderFeignClient;
import com.shopstream.cart.dto.CartItemRequest;
import com.shopstream.cart.dto.OrderLineRequest;
import com.shopstream.cart.dto.OrderReceipt;
import com.shopstream.cart.model.Cart;
import com.shopstream.cart.repository.CartRepository;
import org.springframework.stereotype.Service;
import java.util.List;
@Service
public class CartService {
  private final CartRepository carts;
  private final OrderFeignClient orders;
  public CartService(CartRepository carts, OrderFeignClient orders) { this.carts = carts; this.orders = orders; }
  public Cart get(String userId) { return carts.findById(userId).orElseGet(() -> carts.save(new Cart(userId))); }
  public Cart add(String userId, CartItemRequest request) {
    Cart cart = get(userId); String id = String.valueOf(request.productId());
    cart.getItems().merge(id, request.quantity(), Integer::sum); return carts.save(cart);
  }
  public Cart setQuantity(String userId, Long productId, int quantity) {
    if (quantity <= 0) throw new IllegalArgumentException("Quantity must be greater than zero.");
    Cart cart = get(userId); cart.getItems().put(String.valueOf(productId), quantity); return carts.save(cart);
  }
  public Cart removeItem(String userId, Long productId) {
    Cart cart = get(userId); cart.getItems().remove(String.valueOf(productId)); return carts.save(cart);
  }
  public void clear(String userId) { carts.deleteById(userId); }
  public OrderReceipt checkout(String userId) {
    Cart cart = carts.findById(userId).orElseThrow(() -> new IllegalArgumentException("Cart is empty or does not exist."));
    if (cart.getItems().isEmpty()) throw new IllegalArgumentException("Cannot checkout an empty cart.");
    List<OrderLineRequest> lines = cart.getItems().entrySet().stream()
      .map(e -> new OrderLineRequest(Long.valueOf(e.getKey()), e.getValue())).toList();
    // Feign throws for non-2xx responses. The cart is deleted only after an order is accepted.
    OrderReceipt receipt = orders.createOrder(lines);
    if (receipt == null || receipt.id() == null) throw new IllegalStateException("Order service did not confirm acceptance.");
    carts.deleteById(userId);
    return receipt;
  }
}
