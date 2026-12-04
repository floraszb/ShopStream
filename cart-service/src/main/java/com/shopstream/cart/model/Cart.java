package com.shopstream.cart.model;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.TimeToLive;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
@RedisHash("carts")
public class Cart {
  @Id private String userId;
  private Map<String, Integer> items = new LinkedHashMap<>();
  @TimeToLive(unit = TimeUnit.SECONDS) private Long expiration = 86400L;
  public Cart() {}
  public Cart(String userId) { this.userId = userId; }
  public String getUserId() { return userId; }
  public void setUserId(String userId) { this.userId = userId; }
  public Map<String,Integer> getItems() { return items; }
  public void setItems(Map<String,Integer> items) { this.items = items == null ? new LinkedHashMap<>() : new LinkedHashMap<>(items); }
  public Long getExpiration() { return expiration; }
  public void setExpiration(Long expiration) { this.expiration = expiration; }
}
