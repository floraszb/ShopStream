package com.shopstream.gateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import java.util.UUID;
@Component
public class RequestIdGlobalFilter implements GlobalFilter, Ordered {
  private static final Logger log = LoggerFactory.getLogger(RequestIdGlobalFilter.class);
  @Override public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    String requestId = exchange.getRequest().getHeaders().getFirst("X-Request-Id");
    if (requestId == null || requestId.isBlank()) requestId = UUID.randomUUID().toString();
    final String id = requestId;
    ServerHttpRequest request = exchange.getRequest().mutate().headers(h -> h.set("X-Request-Id", id)).build();
    exchange.getResponse().getHeaders().set("X-Request-Id", id);
    log.info("Gateway request {} {} X-Request-Id={}", request.getMethod(), request.getURI().getPath(), id);
    return chain.filter(exchange.mutate().request(request).build());
  }
  @Override public int getOrder() { return Ordered.HIGHEST_PRECEDENCE; }
}
