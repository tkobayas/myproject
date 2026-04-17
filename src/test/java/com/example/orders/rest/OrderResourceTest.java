package com.example.orders.rest;

import com.example.orders.domain.Customer;
import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;
import com.example.orders.error.CustomerNotFoundException;
import com.example.orders.repository.CustomerRepository;
import com.example.orders.repository.OrderRepository;
import com.example.orders.rest.dto.OrderDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderResourceTest {

    private final OrderRepository orderRepo = mock(OrderRepository.class);
    private final CustomerRepository customerRepo = mock(CustomerRepository.class);
    private final OrderResource resource = new OrderResource(orderRepo, customerRepo);

    @Test
    void returnsMappedDtos_whenCustomerHasOrders() {
        Customer c = new Customer(1L, "Demo");
        when(customerRepo.findByIdOptional(1L)).thenReturn(Optional.of(c));

        Order o1 = new Order();
        o1.id = 102L;
        o1.customerId = 1L;
        o1.createdAt = Instant.parse("2026-04-15T09:30:00Z");
        o1.status = OrderStatus.SHIPPED;
        o1.totalAmount = new BigDecimal("42.00");

        Order o2 = new Order();
        o2.id = 101L;
        o2.customerId = 1L;
        o2.createdAt = Instant.parse("2026-04-10T12:00:00Z");
        o2.status = OrderStatus.PAID;
        o2.totalAmount = new BigDecimal("99.50");

        when(orderRepo.findByCustomerId(1L)).thenReturn(List.of(o1, o2));

        List<OrderDTO> result = resource.listOrdersForCustomer(1L);

        assertEquals(2, result.size());
        assertEquals(102L, result.get(0).id());
        assertEquals(OrderStatus.SHIPPED, result.get(0).status());
        assertEquals(101L, result.get(1).id());
    }

    @Test
    void returnsEmptyList_whenCustomerExistsWithNoOrders() {
        when(customerRepo.findByIdOptional(2L)).thenReturn(Optional.of(new Customer(2L, "Empty")));
        when(orderRepo.findByCustomerId(2L)).thenReturn(List.of());

        List<OrderDTO> result = resource.listOrdersForCustomer(2L);

        assertTrue(result.isEmpty());
    }

    @Test
    void throwsCustomerNotFound_whenCustomerMissing() {
        when(customerRepo.findByIdOptional(999L)).thenReturn(Optional.empty());

        CustomerNotFoundException ex = assertThrows(
                CustomerNotFoundException.class,
                () -> resource.listOrdersForCustomer(999L));

        assertEquals(999L, ex.customerId());
    }
}
