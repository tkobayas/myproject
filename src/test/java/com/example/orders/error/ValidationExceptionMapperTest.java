package com.example.orders.error;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ValidationExceptionMapperTest {

    private final ProblemDetailsFactory factory = new ProblemDetailsFactory();
    private final UriInfo uriInfo = mock(UriInfo.class);
    private final ValidationExceptionMapper mapper = new ValidationExceptionMapper(factory, uriInfo);

    @Test
    void returns400_withViolationsArray() {
        when(uriInfo.getPath()).thenReturn("/customers/-3/orders");

        ConstraintViolation<?> cv = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn("listOrdersForCustomer.customerId");
        when(cv.getPropertyPath()).thenReturn(path);
        when(cv.getMessage()).thenReturn("must be greater than or equal to 1");

        ConstraintViolationException ex = new ConstraintViolationException("validation failed", Set.of(cv));

        Response r = mapper.toResponse(ex);

        assertEquals(400, r.getStatus());
        ProblemDetails body = (ProblemDetails) r.getEntity();
        assertEquals(ProblemDetailsFactory.TYPE_INVALID_PARAMETER, body.type());
        assertEquals(400, body.status());
        assertNotNull(body.violations());
        assertEquals(1, body.violations().size());
        assertEquals("customerId", body.violations().get(0).field());
        assertEquals("must be greater than or equal to 1", body.violations().get(0).message());
    }
}
