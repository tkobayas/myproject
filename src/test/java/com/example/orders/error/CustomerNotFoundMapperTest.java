package com.example.orders.error;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CustomerNotFoundMapperTest {

    private final ProblemDetailsFactory factory = new ProblemDetailsFactory();
    private final UriInfo uriInfo = mock(UriInfo.class);
    private final CustomerNotFoundMapper mapper = new CustomerNotFoundMapper(factory, uriInfo);

    @Test
    void returns404_withProblemJson_andDetailFromAccessor() {
        when(uriInfo.getPath()).thenReturn("/customers/42/orders");

        Response r = mapper.toResponse(new CustomerNotFoundException(42L));

        assertEquals(404, r.getStatus());
        assertEquals(MediaType.valueOf("application/problem+json"), r.getMediaType());

        ProblemDetails body = (ProblemDetails) r.getEntity();
        assertEquals(ProblemDetailsFactory.TYPE_CUSTOMER_NOT_FOUND, body.type());
        assertEquals("Customer not found", body.title());
        assertEquals(404, body.status());
        assertEquals("No customer exists with id 42", body.detail());
        assertEquals("/customers/42/orders", body.instance());
        assertNull(body.violations());
    }
}
