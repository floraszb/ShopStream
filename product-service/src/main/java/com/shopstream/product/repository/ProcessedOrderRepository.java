package com.shopstream.product.repository;

import com.shopstream.product.model.ProcessedOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedOrderRepository
        extends JpaRepository<ProcessedOrder, Long> {
}