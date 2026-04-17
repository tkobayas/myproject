package com.example.orders.error;

import jakarta.inject.Inject;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class CustomerNotFoundMapper implements ExceptionMapper<CustomerNotFoundException> {

    private final ProblemDetailsFactory factory;
    private final UriInfo uriInfo;

    @Inject
    public CustomerNotFoundMapper(ProblemDetailsFactory factory, @Context UriInfo uriInfo) {
        this.factory = factory;
        this.uriInfo = uriInfo;
    }

    @Override
    public Response toResponse(CustomerNotFoundException ex) {
        ProblemDetails body = factory.customerNotFound(ex.customerId(), "/" + uriInfo.getPath());
        return Response.status(404)
                .type("application/problem+json")
                .entity(body)
                .build();
    }
}
