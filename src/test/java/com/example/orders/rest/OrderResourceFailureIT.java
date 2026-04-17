package com.example.orders.rest;

import com.example.orders.domain.Customer;
import com.example.orders.repository.CustomerRepository;
import com.example.orders.repository.OrderRepository;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;

@QuarkusTest
class OrderResourceFailureIT {

    @InjectMock
    OrderRepository orderRepo;

    @InjectMock
    CustomerRepository customerRepo;

    @Test
    void repoThrows_returns500_problemJson_withoutLeaks() {
        when(customerRepo.findByIdOptional(1L))
            .thenReturn(Optional.of(new Customer(1L, "Demo")));
        when(orderRepo.findByCustomerId(1L))
            .thenThrow(new RuntimeException("simulated DB failure — secret=abc"));

        Response r = given()
                .when().get("/customers/1/orders")
                .then().statusCode(500)
                       .contentType("application/problem+json")
                       .body("type", equalTo("about:blank"))
                       .body("title", equalTo("Internal Server Error"))
                       .body("status", equalTo(500))
                       .body("detail", equalTo("An unexpected error occurred"))
                .extract().response();

        String raw = r.asString();
        assertFalse(raw.contains("RuntimeException"),
                "body must not leak the exception class name");
        assertFalse(raw.contains("simulated DB failure"),
                "body must not leak the exception message");
        assertFalse(raw.contains("\"violations\""),
                "500 body must not include a violations field");
    }
}
