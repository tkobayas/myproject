package com.example.orders.rest;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

@QuarkusTest
class OrderResourceIT {

    @Test
    void knownCustomer_returnsOrders_sortedDesc() {
        given().when().get("/customers/1/orders")
               .then().statusCode(200)
                      .contentType("application/json")
                      .body("size()", equalTo(2))
                      .body("id", contains(102, 101))
                      .body("[0].status", equalTo("SHIPPED"))
                      .body("[1].status", equalTo("PAID"));
    }

    @Test
    void knownCustomer_withNoOrders_returnsEmptyArray() {
        given().when().get("/customers/2/orders")
               .then().statusCode(200)
                      .contentType("application/json")
                      .body("$", empty());
    }

    @Test
    void unknownCustomer_returns404_problemJson() {
        given().when().get("/customers/999/orders")
               .then().statusCode(404)
                      .contentType("application/problem+json")
                      .body("type", containsString("customer-not-found"))
                      .body("title", equalTo("Customer not found"))
                      .body("status", equalTo(404))
                      .body("detail", equalTo("No customer exists with id 999"))
                      .body("instance", equalTo("/customers/999/orders"));
    }

    @Test
    void negativeCustomerId_returns400_problemJsonWithViolations() {
        given().when().get("/customers/-1/orders")
               .then().statusCode(400)
                      .contentType("application/problem+json")
                      .body("type", containsString("invalid-parameter"))
                      .body("title", equalTo("Invalid request parameter"))
                      .body("status", equalTo(400))
                      .body("violations", hasSize(1))
                      .body("violations[0].field", equalTo("customerId"))
                      .body("violations[0].message", containsString("greater than or equal to 1"));
    }

    @Test
    void nonNumericCustomerId_returnsDefault404_routeMismatch() {
        given().when().get("/customers/abc/orders")
               .then().statusCode(404);
    }
}
