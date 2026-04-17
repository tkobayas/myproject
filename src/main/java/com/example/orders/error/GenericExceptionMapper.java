package com.example.orders.error;

import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

@Provider
public class GenericExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(GenericExceptionMapper.class);

    private final ProblemDetailsFactory factory;
    private final UriInfo uriInfo;

    @Inject
    public GenericExceptionMapper(ProblemDetailsFactory factory, @Context UriInfo uriInfo) {
        this.factory = factory;
        this.uriInfo = uriInfo;
    }

    @Override
    public Response toResponse(Throwable ex) {
        // JAX-RS already decided the HTTP status for WebApplicationException
        // (e.g. NotFoundException for route mismatches) — don't rewrite it as 500.
        if (ex instanceof WebApplicationException wae) {
            return wae.getResponse();
        }
        LOG.errorf(ex, "Unhandled exception at %s", uriInfo.getPath());
        ProblemDetails body = factory.internalError(uriInfo.getPath());
        return Response.status(500)
                .type("application/problem+json")
                .entity(body)
                .build();
    }
}
