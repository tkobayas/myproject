package com.example.orders.repository;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class OrderRepositoryTest {

    @Inject OrderRepository orders;

    @Test
    void findByCustomerId_returnsOrdersSortedByCreatedAtDesc() {
        List<Order> result = orders.findByCustomerId(1L);

        assertEquals(2, result.size(), "customer 1 should have 2 seeded orders");
        assertEquals(102L, result.get(0).id);
        assertEquals(101L, result.get(1).id);
        assertEquals(OrderStatus.SHIPPED, result.get(0).status);
    }

    @Test
    void findByCustomerId_emptyCustomer_returnsEmptyList() {
        List<Order> result = orders.findByCustomerId(2L);

        assertTrue(result.isEmpty(), "customer 2 has no seeded orders");
    }

    @Test
    void findByCustomerId_unknownCustomer_returnsEmptyList() {
        List<Order> result = orders.findByCustomerId(999L);

        assertTrue(result.isEmpty(), "unknown customer id returns empty, not error");
    }
}
