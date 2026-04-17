package com.example.orders.error;

public class CustomerNotFoundException extends RuntimeException {

    private final Long customerId;

    public CustomerNotFoundException(Long customerId) {
        super("No customer exists with id " + customerId);
        this.customerId = customerId;
    }

    public Long customerId() {
        return customerId;
    }
}
