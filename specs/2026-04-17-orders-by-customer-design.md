# Design — Fetch orders by customer ID

**Date:** 2026-04-17
**Status:** Approved (pending user review of this document)
**Scope:** Quarkus REST endpoint to fetch a customer's orders, plus the minimum bootstrap needed to run it.

---

## 1. Goal

Deliver a runnable Quarkus vertical slice that exposes one endpoint:

```
GET /customers/{customerId}/orders → List<OrderDTO>
```

with production-shaped error handling (RFC 7807 Problem Details) for the three error paths the endpoint can realistically produce: unknown customer (404), invalid parameter (400), unexpected failure (500).

This is a greenfield repository — the design includes the bootstrap (pom, config, package layout, entities, repositories) required to run and test the endpoint end to end.

## 2. Non-goals

- Authentication / authorization (no 401 / 403)
- Rate limiting (no 429)
- Pagination or sorting controls (response is full list sorted by `createdAt DESC`)
- Order creation / update / delete endpoints
- Line items on orders
- Customer CRUD endpoints (the `Customer` entity exists solely to enable the 404 path)
- Correlation-id propagation (noted as a future hook in §7)
- Performance / load testing

## 3. Architectural decisions

| Decision | Choice | Rationale |
|---|---|---|
| Persistence | H2 via Panache (Hibernate ORM) | Realistic JPA idioms without requiring Docker. |
| Customer modelling | `Customer` entity with `id`, `name` | Required to distinguish "unknown customer" (404) from "no orders" (200 + `[]`). |
| URL shape | `GET /customers/{customerId}/orders` | Nested route expresses the relationship; 404 on the path is idiomatic. |
| Error format | RFC 7807 `application/problem+json` | Standardised, first-class Quarkus support. |
| Layering | Repository + Resource, no service layer | The resource is a pass-through; a service would be premature layering. |
| Pagination | None | YAGNI for starter scope; can add later with a response envelope if needed. |
| Response type | Immutable `OrderDTO` record | Decouples wire format from the JPA entity. |

## 4. Architecture

Single Quarkus application, single Maven module.

```
com.example.orders
├── rest/             OrderResource
├── rest/dto/         OrderDTO
├── domain/           Order, Customer, OrderStatus
├── repository/       OrderRepository, CustomerRepository
└── error/            CustomerNotFoundException,
                      ProblemDetails,             (record — body shape)
                      ProblemDetailsFactory,      (builds ProblemDetails from UriInfo + fields)
                      CustomerNotFoundMapper,     (ExceptionMapper<CustomerNotFoundException> → 404)
                      ValidationExceptionMapper,  (ExceptionMapper<ConstraintViolationException> → 400)
                      GenericExceptionMapper      (ExceptionMapper<Throwable> → 500)
```

**Quarkus extensions:**

- `quarkus-resteasy-reactive-jackson`
- `quarkus-hibernate-orm-panache`
- `quarkus-jdbc-h2`
- `quarkus-hibernate-validator`
- `quarkus-smallrye-openapi` (for `/q/openapi`)

**Boundaries (isolation check):**

- `OrderResource` — depends only on the two repositories, the exception type, and `OrderDTO`. Unit-testable by mocking the repositories.
- Repositories — thin wrappers on Panache. Integration-tested against H2.
- `ProblemDetailsMapper` — depends only on exception types. Unit-testable in isolation.
- Entities — no outbound dependencies. Mapped to DTO by `OrderDTO.from(Order)`.

## 5. Components

### 5.1 `Order` (JPA entity)

| Field | Type | Notes |
|---|---|---|
| `id` | `Long` | `@Id @GeneratedValue` |
| `customerId` | `Long` | FK column only (no JPA relationship) |
| `createdAt` | `Instant` | Non-null |
| `status` | `OrderStatus` | `@Enumerated(EnumType.STRING)` |
| `totalAmount` | `BigDecimal` | `precision=19, scale=2` |

### 5.2 `Customer` (JPA entity)

| Field | Type | Notes |
|---|---|---|
| `id` | `Long` | `@Id @GeneratedValue` |
| `name` | `String` | Non-null |

### 5.3 `OrderStatus` (enum)

Values: `NEW`, `PAID`, `SHIPPED`, `CANCELLED`.

### 5.4 `OrderRepository`

```java
@ApplicationScoped
public class OrderRepository implements PanacheRepository<Order> {
    public List<Order> findByCustomerId(Long customerId) {
        return list("customerId = ?1 order by createdAt desc", customerId);
    }
}
```

### 5.5 `CustomerRepository`

```java
@ApplicationScoped
public class CustomerRepository implements PanacheRepository<Customer> { }
```

Only `findByIdOptional(Long)` is used, inherited from `PanacheRepository`.

### 5.6 `OrderDTO`

```java
public record OrderDTO(
    Long id,
    Long customerId,
    Instant createdAt,
    OrderStatus status,
    BigDecimal totalAmount
) {
    public static OrderDTO from(Order o) { /* field-by-field copy */ }
}
```

### 5.7 `OrderResource`

```java
@Path("/customers/{customerId}/orders")
@Produces(MediaType.APPLICATION_JSON)
public class OrderResource {

    private final OrderRepository orders;
    private final CustomerRepository customers;

    @Inject
    public OrderResource(OrderRepository orders, CustomerRepository customers) {
        this.orders = orders;
        this.customers = customers;
    }

    @GET
    @Transactional
    public List<OrderDTO> listOrdersForCustomer(
        @PathParam("customerId") @Min(1) Long customerId
    ) {
        customers.findByIdOptional(customerId)
                 .orElseThrow(() -> new CustomerNotFoundException(customerId));
        return orders.findByCustomerId(customerId).stream()
                     .map(OrderDTO::from)
                     .toList();
    }
}
```

Constructor injection is used so the unit tests in §8.1 can construct the resource with mocked repositories without reflection.

### 5.8 `CustomerNotFoundException`

```java
public class CustomerNotFoundException extends RuntimeException {
    private final Long customerId;
    public CustomerNotFoundException(Long customerId) {
        super("No customer exists with id " + customerId);
        this.customerId = customerId;
    }
    public Long customerId() { return customerId; }
}
```

Domain exception — not HTTP-aware. The mapper translates it to a 404.

### 5.9 Problem Details machinery

Three separate `@Provider` classes (Java generic erasure prevents implementing
`ExceptionMapper<A>` and `ExceptionMapper<B>` on the same class) share a common
`ProblemDetailsFactory`:

- `CustomerNotFoundMapper implements ExceptionMapper<CustomerNotFoundException>` → 404.
  `detail` is built as `"No customer exists with id " + ex.customerId()` — read from the
  `customerId()` accessor on the exception, not from `getMessage()`, so the wire format
  stays decoupled from the Java exception message.
- `ValidationExceptionMapper implements ExceptionMapper<ConstraintViolationException>` → 400.
  Fires on `@Min(1)` violations. Walks `ex.getConstraintViolations()` to populate the
  `violations` array.
- `GenericExceptionMapper implements ExceptionMapper<Throwable>` → 500.
  Generic fixed `detail` string. Never exposes the exception class name or stack trace.

Each mapper receives `@Context UriInfo` and delegates to `ProblemDetailsFactory` to
build the response body and set `Content-Type: application/problem+json`.

`ProblemDetails` itself is a Jackson-serialisable record:

```java
public record ProblemDetails(
    String type,
    String title,
    int status,
    String detail,
    String instance,
    List<Violation> violations  // null when not applicable; Jackson omits via @JsonInclude
) {
    public record Violation(String field, String message) { }
}
```

## 6. Data flow

Happy path for `GET /customers/42/orders`:

1. **Route match** — JAX-RS binds `{customerId}` to `Long`. Non-numeric (`"abc"`) → route doesn't match → stack 404 (not our problem+json; documented behaviour).
2. **Validation** — `@Min(1)` runs before the method body. Values `≤ 0` throw `ConstraintViolationException` → mapper → 400 problem+json.
3. **Customer lookup** — `customerRepo.findByIdOptional(42)`. If empty → throw `CustomerNotFoundException(42)` → mapper → 404 problem+json.
4. **Orders lookup** — `orderRepo.findByCustomerId(42)` → `List<Order>` (possibly empty).
5. **Map to DTO** — `.stream().map(OrderDTO::from).toList()`.
6. **Serialize** — Jackson → `application/json`, 200 OK.

The method is annotated `@Transactional` — single short read transaction wrapping both repository calls.

## 7. Error handling

All error responses are `application/problem+json` per RFC 7807.

### 7.1 404 — customer not found

```json
{
  "type": "https://myproject.example/problems/customer-not-found",
  "title": "Customer not found",
  "status": 404,
  "detail": "No customer exists with id 42",
  "instance": "/customers/42/orders"
}
```

### 7.2 400 — invalid customer id

```json
{
  "type": "https://myproject.example/problems/invalid-parameter",
  "title": "Invalid request parameter",
  "status": 400,
  "detail": "customerId: must be greater than or equal to 1",
  "instance": "/customers/-3/orders",
  "violations": [
    { "field": "customerId", "message": "must be greater than or equal to 1" }
  ]
}
```

The `violations` array is an RFC 7807 extension (the RFC allows arbitrary additional fields).

### 7.3 500 — unexpected failure

```json
{
  "type": "about:blank",
  "title": "Internal Server Error",
  "status": 500,
  "detail": "An unexpected error occurred",
  "instance": "/customers/42/orders"
}
```

The fallback mapper **never** includes the exception class name or stack trace in the response body. The full stack is logged server-side at `ERROR`. Correlation-id propagation is a future enhancement — the mapper has a natural hook point for it when that work happens.

## 8. Testing

### 8.1 Unit tests (fast, no Quarkus boot)

- `CustomerNotFoundMapperTest` — `toResponse(new CustomerNotFoundException(42L))` returns
  status 404, media type `application/problem+json`, body has `detail="No customer exists
  with id 42"`, `title="Customer not found"`, and the expected `type` URI.
- `ValidationExceptionMapperTest` — constructs a `ConstraintViolationException` via the
  Bean Validation API with one violation on `customerId`; asserts status 400 and a
  populated single-element `violations` array.
- `GenericExceptionMapperTest` — `toResponse(new RuntimeException("boom"))` returns
  status 500 with the fixed generic `detail` and **no** stack trace or class name in the body.
- `OrderResourceTest` (Mockito-mocked repositories)
  - Customer exists, repo returns two orders → list of two DTOs in the same order.
  - Customer exists, repo returns empty list → `[]`.
  - Customer missing (`findByIdOptional` returns `Optional.empty()`) → throws `CustomerNotFoundException` with the expected id.

### 8.2 Integration test — `OrderResourceIT` (`@QuarkusTest` + REST Assured)

Seed via `import.sql`: one `Customer(id=1, "Demo")` with two orders, one `Customer(id=2, "Empty")` with zero orders.

- 200 — `GET /customers/1/orders` returns the two seeded orders (sorted `createdAt DESC`).
- 200 — `GET /customers/2/orders` returns `[]`.
- 404 — `GET /customers/999/orders` returns `application/problem+json` with `status=404`, `title="Customer not found"`.
- 400 — `GET /customers/-1/orders` returns `application/problem+json` with `status=400` and a `violations` array.
- 404 — `GET /customers/abc/orders` returns the default Quarkus 404 (route mismatch); asserts the documented fallthrough behaviour.
- 500 — a `@QuarkusTestResource` forces `OrderRepository.findByCustomerId` to throw; asserts generic 500 problem+json with no stack trace leak.

H2 config: `quarkus.hibernate-orm.database.generation=drop-and-create` with `import.sql` for seed data.

### 8.3 Explicit non-goals

- Performance / load
- Concurrent writes (read-only endpoint)
- OpenAPI contract verification (deferred)

## 9. Configuration summary (`application.properties`)

```properties
# JDBC / H2
quarkus.datasource.db-kind=h2
quarkus.datasource.jdbc.url=jdbc:h2:mem:orders;DB_CLOSE_DELAY=-1

# Hibernate
quarkus.hibernate-orm.database.generation=drop-and-create
quarkus.hibernate-orm.sql-load-script=import.sql

# OpenAPI
quarkus.smallrye-openapi.info-title=Orders API
```

## 10. Open questions (none blocking implementation)

- Should the 404 `type` URI be promoted to a real documented URL at some point? (Currently a placeholder under `https://myproject.example/problems/...`.) Decide when a public docs site exists.
- Correlation-id propagation — deferred; will be re-evaluated once observability is addressed in a separate piece of work.
