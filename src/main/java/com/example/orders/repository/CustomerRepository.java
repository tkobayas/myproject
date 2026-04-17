package com.example.orders.repository;

import com.example.orders.domain.Customer;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class CustomerRepository implements PanacheRepository<Customer> {
    // no custom methods — uses inherited findByIdOptional
}
