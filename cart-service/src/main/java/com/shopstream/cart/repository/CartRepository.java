package com.shopstream.cart.repository;
import com.shopstream.cart.model.Cart;
import org.springframework.data.repository.CrudRepository;
public interface CartRepository extends CrudRepository<Cart, String> {}
