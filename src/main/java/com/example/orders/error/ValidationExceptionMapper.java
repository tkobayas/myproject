package com.example.orders.error;

import jakarta.inject.Inject;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.List;

@Provider
public class ValidationExceptionMapper implements ExceptionMapper<ConstraintViolationException> {

    private final ProblemDetailsFactory factory;
    private final UriInfo uriInfo;

    @Inject
    public ValidationExceptionMapper(ProblemDetailsFactory factory, @Context UriInfo uriInfo) {
        this.factory = factory;
        this.uriInfo = uriInfo;
    }

    @Override
    public Response toResponse(ConstraintViolationException ex) {
        List<ProblemDetails.Violation> violations = ex.getConstraintViolations().stream()
                .map(this::toViolation)
                .toList();

        String detail = violations.isEmpty()
                ? "Request parameters failed validation"
                : violations.get(0).field() + ": " + violations.get(0).message();

        ProblemDetails body = factory.invalidParameter(detail, violations, "/" + uriInfo.getPath());
        return Response.status(400)
                .type("application/problem+json")
                .entity(body)
                .build();
    }

    private ProblemDetails.Violation toViolation(ConstraintViolation<?> cv) {
        String path = cv.getPropertyPath().toString();
        int dot = path.lastIndexOf('.');
        String field = dot >= 0 ? path.substring(dot + 1) : path;
        return new ProblemDetails.Violation(field, cv.getMessage());
    }
}
