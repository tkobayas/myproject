package com.example.orders.rest;

import com.example.orders.error.CustomerNotFoundException;
import com.example.orders.repository.CustomerRepository;
import com.example.orders.repository.OrderRepository;
import com.example.orders.rest.dto.OrderDTO;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/customers/{customerId}/orders")
@Produces(MediaType.APPLICATION_JSON)
public class OrderResource {

    private final OrderRepository orders;
    private final CustomerRepository customers;

    @Inject
    public OrderResource(OrderRepository orders, CustomerRepository customers) {
        this.orders = orders;
        this.customers = customers;
    }

    @GET
    @Transactional
    public List<OrderDTO> listOrdersForCustomer(
            @PathParam("customerId") @Min(1) Long customerId) {

        customers.findByIdOptional(customerId)
                 .orElseThrow(() -> new CustomerNotFoundException(customerId));

        return orders.findByCustomerId(customerId).stream()
                     .map(OrderDTO::from)
                     .toList();
    }
}
