package com.example.orders.repository;

import com.example.orders.domain.Order;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class OrderRepository implements PanacheRepository<Order> {

    public List<Order> findByCustomerId(Long customerId) {
        return list("customerId = ?1 order by createdAt desc", customerId);
    }
}
