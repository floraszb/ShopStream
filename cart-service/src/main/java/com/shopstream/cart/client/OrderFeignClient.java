package com.shopstream.cart.client;
import com.shopstream.cart.dto.OrderLineRequest;
import com.shopstream.cart.dto.OrderReceipt;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.List;
@FeignClient(name = "order-service")
public interface OrderFeignClient {
  @PostMapping("/orders") OrderReceipt createOrder(@RequestBody List<OrderLineRequest> items);
}
