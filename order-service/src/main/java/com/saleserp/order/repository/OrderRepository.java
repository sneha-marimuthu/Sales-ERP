package com.saleserp.order.repository;

import com.saleserp.order.entity.SalesOrder;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<SalesOrder, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<SalesOrder> findWithItemsById(Long id);

    @EntityGraph(attributePaths = "items")
    List<SalesOrder> findByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = "items")
    List<SalesOrder> findAllByOrderByCreatedAtDesc();
}
