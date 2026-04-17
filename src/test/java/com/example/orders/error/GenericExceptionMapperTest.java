package com.example.orders.error;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GenericExceptionMapperTest {

    private final ProblemDetailsFactory factory = new ProblemDetailsFactory();
    private final UriInfo uriInfo = mock(UriInfo.class);
    private final GenericExceptionMapper mapper = new GenericExceptionMapper(factory, uriInfo);

    @Test
    void returns500_withGenericBody_andNoInternalDetailsLeaked() {
        when(uriInfo.getPath()).thenReturn("/customers/42/orders");

        Response r = mapper.toResponse(new RuntimeException("DB down: secret connection string"));

        assertEquals(500, r.getStatus());
        ProblemDetails body = (ProblemDetails) r.getEntity();
        assertEquals("about:blank", body.type());
        assertEquals("Internal Server Error", body.title());
        assertEquals(500, body.status());
        assertEquals("An unexpected error occurred", body.detail());
        assertNull(body.violations());

        String bodyString = body.toString();
        assertFalse(bodyString.contains("RuntimeException"),
                "body must not leak the exception class name");
        assertFalse(bodyString.contains("DB down"),
                "body must not leak the original exception message");
    }
}
