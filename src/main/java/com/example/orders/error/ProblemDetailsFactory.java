package com.example.orders.error;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class ProblemDetailsFactory {

    public static final String TYPE_CUSTOMER_NOT_FOUND =
            "https://myproject.example/problems/customer-not-found";
    public static final String TYPE_INVALID_PARAMETER =
            "https://myproject.example/problems/invalid-parameter";
    public static final String TYPE_INTERNAL_ERROR = "about:blank";

    public ProblemDetails customerNotFound(Long customerId, String instance) {
        return new ProblemDetails(
                TYPE_CUSTOMER_NOT_FOUND,
                "Customer not found",
                404,
                "No customer exists with id " + customerId,
                instance,
                null);
    }

    public ProblemDetails invalidParameter(String detail, List<ProblemDetails.Violation> violations, String instance) {
        return new ProblemDetails(
                TYPE_INVALID_PARAMETER,
                "Invalid request parameter",
                400,
                detail,
                instance,
                violations);
    }

    public ProblemDetails internalError(String instance) {
        return new ProblemDetails(
                TYPE_INTERNAL_ERROR,
                "Internal Server Error",
                500,
                "An unexpected error occurred",
                instance,
                null);
    }
}
