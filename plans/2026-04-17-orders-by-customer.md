# Orders-by-Customer Endpoint Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship a Quarkus REST endpoint `GET /customers/{customerId}/orders` that returns a customer's orders as JSON and produces RFC 7807 `application/problem+json` for the 404 / 400 / 500 error paths.

**Architecture:** Single Quarkus application, single Maven module. Two JPA entities (`Customer`, `Order`), two `PanacheRepository` classes, one resource, one DTO record, three `ExceptionMapper` providers sharing a `ProblemDetailsFactory`. No service layer — the resource is an ~8-line pass-through.

**Tech Stack:** Java 17, Quarkus 3.15.1 (RESTEasy Reactive + Jackson), Hibernate ORM with Panache, H2 in-memory, Hibernate Validator, SmallRye OpenAPI, JUnit 5, Mockito, REST Assured.

---

## Spec & issues

- **Spec:** `specs/2026-04-17-orders-by-customer-design.md` (commit f3f048d)
- **Epic:** #1 — Add orders-by-customer REST endpoint with RFC 7807 error handling
- **Children:** #2 bootstrap · #3 domain + repos · #4 resource happy path · #5 error handling · #6 integration tests

## Repository layout

All production code and tests live in the workspace repo at
`/home/tkobayas/claude/public/myproject/` — the same repo that holds `specs/` and this plan. The CLAUDE.md `Project repo` pointer (`/home/tkobayas/usr/work/cc-praxis-getting-started/myproject/`) is an intended split that was never materialised. Code goes here.

## File structure

```
myproject/
├── pom.xml                                                        [Phase 1]
├── src/main/resources/
│   ├── application.properties                                     [Phase 1]
│   └── import.sql                                                 [Phase 2]
├── src/main/java/com/example/orders/
│   ├── domain/
│   │   ├── Customer.java                                          [Phase 2]
│   │   ├── Order.java                                             [Phase 2]
│   │   └── OrderStatus.java                                       [Phase 2]
│   ├── repository/
│   │   ├── CustomerRepository.java                                [Phase 2]
│   │   └── OrderRepository.java                                   [Phase 2]
│   ├── rest/
│   │   ├── OrderResource.java                                     [Phase 3]
│   │   └── dto/
│   │       └── OrderDTO.java                                      [Phase 3]
│   └── error/
│       ├── CustomerNotFoundException.java                         [Phase 3]
│       ├── ProblemDetails.java                                    [Phase 4]
│       ├── ProblemDetailsFactory.java                             [Phase 4]
│       ├── CustomerNotFoundMapper.java                            [Phase 4]
│       ├── ValidationExceptionMapper.java                         [Phase 4]
│       └── GenericExceptionMapper.java                            [Phase 4]
└── src/test/java/com/example/orders/
    ├── repository/
    │   └── OrderRepositoryTest.java                               [Phase 2]
    ├── rest/
    │   ├── OrderResourceTest.java                                 [Phase 3]
    │   ├── OrderResourceIT.java                                   [Phase 5]
    │   └── OrderResourceFailureIT.java                            [Phase 5]
    └── error/
        ├── CustomerNotFoundMapperTest.java                        [Phase 4]
        ├── ValidationExceptionMapperTest.java                     [Phase 4]
        └── GenericExceptionMapperTest.java                        [Phase 4]
```

## Conventions

- **Maven install rule (global CLAUDE.md):** after modifying the Maven module, run `mvn -pl . -am install` (or `mvn install` since this is single-module) before running other modules. Here it's a single module, so `mvn verify` at the root is enough for the tests.
- **Commits per slice:** each phase ends with one commit. The last commit of each phase uses `Closes #N` for its child issue. Intermediate phase commits (if any) use `Refs #N`.
- **Commit attribution:** all commits include `Co-Authored-By: Claude Opus 4.7 (1M context) <noreply@anthropic.com>`.
- **Non-goals from spec §2 stay out:** no auth, no rate limiting, no pagination, no line items, no order CRUD, no customer CRUD, no correlation-id propagation, no perf tests.

---

## Phase 1 — Bootstrap Quarkus project (Closes #2)

### Task 1.1: Create `pom.xml`

**Files:** Create `pom.xml`

- [ ] **Step 1: Write the pom**

Create `pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>

  <groupId>com.example</groupId>
  <artifactId>orders-service</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <packaging>jar</packaging>

  <properties>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    <maven.compiler.release>17</maven.compiler.release>
    <quarkus.platform.group-id>io.quarkus.platform</quarkus.platform.group-id>
    <quarkus.platform.artifact-id>quarkus-bom</quarkus.platform.artifact-id>
    <quarkus.platform.version>3.15.1</quarkus.platform.version>
    <compiler-plugin.version>3.13.0</compiler-plugin.version>
    <surefire-plugin.version>3.5.0</surefire-plugin.version>
    <failsafe-plugin.version>3.5.0</failsafe-plugin.version>
  </properties>

  <dependencyManagement>
    <dependencies>
      <dependency>
        <groupId>${quarkus.platform.group-id}</groupId>
        <artifactId>${quarkus.platform.artifact-id}</artifactId>
        <version>${quarkus.platform.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
    </dependencies>
  </dependencyManagement>

  <dependencies>
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-resteasy-reactive-jackson</artifactId>
    </dependency>
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-hibernate-orm-panache</artifactId>
    </dependency>
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-jdbc-h2</artifactId>
    </dependency>
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-hibernate-validator</artifactId>
    </dependency>
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-smallrye-openapi</artifactId>
    </dependency>
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-smallrye-health</artifactId>
    </dependency>

    <!-- Test -->
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-junit5</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>io.quarkus</groupId>
      <artifactId>quarkus-junit5-mockito</artifactId>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>io.rest-assured</groupId>
      <artifactId>rest-assured</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>${quarkus.platform.group-id}</groupId>
        <artifactId>quarkus-maven-plugin</artifactId>
        <version>${quarkus.platform.version}</version>
        <extensions>true</extensions>
        <executions>
          <execution>
            <goals>
              <goal>build</goal>
              <goal>generate-code</goal>
              <goal>generate-code-tests</goal>
            </goals>
          </execution>
        </executions>
      </plugin>
      <plugin>
        <artifactId>maven-compiler-plugin</artifactId>
        <version>${compiler-plugin.version}</version>
      </plugin>
      <plugin>
        <artifactId>maven-surefire-plugin</artifactId>
        <version>${surefire-plugin.version}</version>
        <configuration>
          <systemPropertyVariables>
            <java.util.logging.manager>org.jboss.logmanager.LogManager</java.util.logging.manager>
          </systemPropertyVariables>
        </configuration>
      </plugin>
      <plugin>
        <artifactId>maven-failsafe-plugin</artifactId>
        <version>${failsafe-plugin.version}</version>
        <executions>
          <execution>
            <goals>
              <goal>integration-test</goal>
              <goal>verify</goal>
            </goals>
          </execution>
        </executions>
        <configuration>
          <systemPropertyVariables>
            <java.util.logging.manager>org.jboss.logmanager.LogManager</java.util.logging.manager>
          </systemPropertyVariables>
        </configuration>
      </plugin>
    </plugins>
  </build>
</project>
```

### Task 1.2: Create `application.properties`

**Files:** Create `src/main/resources/application.properties`

- [ ] **Step 1: Write the properties**

Create `src/main/resources/application.properties`:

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

### Task 1.3: Create package skeleton

**Files:** Create empty `package-info.java` in each package

- [ ] **Step 1: Create the directories and placeholder files**

```bash
mkdir -p src/main/java/com/example/orders/domain \
         src/main/java/com/example/orders/repository \
         src/main/java/com/example/orders/rest/dto \
         src/main/java/com/example/orders/error \
         src/test/java/com/example/orders/repository \
         src/test/java/com/example/orders/rest \
         src/test/java/com/example/orders/error
```

Create `src/main/java/com/example/orders/package-info.java`:

```java
/** Orders service — see specs/2026-04-17-orders-by-customer-design.md. */
package com.example.orders;
```

No `package-info.java` needed in subpackages — they will be filled by Phase 2+.

### Task 1.4: Compile and smoke-test

- [ ] **Step 1: Compile**

Run: `mvn clean compile`
Expected: `BUILD SUCCESS`. If Maven downloads dependencies for the first time it may take minutes.

- [ ] **Step 2: Install to local repo (global CLAUDE.md rule)**

Run: `mvn install -DskipTests`
Expected: `BUILD SUCCESS` and the jar installed under `~/.m2/repository/com/example/orders-service/1.0.0-SNAPSHOT/`.

- [ ] **Step 3: Start dev mode in the background and probe `/q/health`**

Run: `mvn quarkus:dev -Dquarkus.http.port=8081 > /tmp/quarkus-phase1.log 2>&1 &`
Wait ~10 seconds for startup (watch log for `Listening on:`).

Run: `curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8081/q/health`
Expected: `200`

Run: `curl -s http://localhost:8081/q/openapi | head -5`
Expected: a YAML openapi document (may be mostly empty — there are no endpoints yet).

- [ ] **Step 4: Stop dev mode**

Run: `pkill -f 'quarkus:dev' || true`
Verify the process is gone: `pgrep -f 'quarkus:dev'` should return nothing.

### Task 1.5: Commit Phase 1

- [ ] **Step 1: Stage and commit**

```bash
git add pom.xml src/main/resources/application.properties src/main/java/com/example/orders/package-info.java
git commit -m "$(cat <<'EOF'
feat: bootstrap Quarkus project skeleton

- pom.xml with Quarkus 3.15.1 BOM and chosen extensions
- application.properties per spec §9
- package skeleton com.example.orders.{domain,repository,rest,rest.dto,error}

Closes #2
Refs #1

Co-Authored-By: Claude Opus 4.7 (1M context) <noreply@anthropic.com>
EOF
)"
```

- [ ] **Step 2: Verify commit**

Run: `git log --oneline -2`
Expected: new commit on top of `f3f048d spec: add orders-by-customer endpoint design`.

---

## Phase 2 — Domain model + repositories (Closes #3)

### Task 2.1: Create `OrderStatus` enum

**Files:** Create `src/main/java/com/example/orders/domain/OrderStatus.java`

- [ ] **Step 1: Write the enum**

```java
package com.example.orders.domain;

public enum OrderStatus {
    NEW, PAID, SHIPPED, CANCELLED
}
```

### Task 2.2: Create `Customer` entity

**Files:** Create `src/main/java/com/example/orders/domain/Customer.java`

- [ ] **Step 1: Write the entity**

```java
package com.example.orders.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public String name;

    public Customer() { }

    public Customer(Long id, String name) {
        this.id = id;
        this.name = name;
    }
}
```

Public fields are idiomatic in Panache-managed entities. No accessors needed.

### Task 2.3: Create `Order` entity

**Files:** Create `src/main/java/com/example/orders/domain/Order.java`

- [ ] **Step 1: Write the entity**

```java
package com.example.orders.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "customer_id", nullable = false)
    public Long customerId;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public OrderStatus status;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    public BigDecimal totalAmount;

    public Order() { }
}
```

No JPA relationship to `Customer` — `customerId` is a plain FK column (spec §5.1).

### Task 2.4: Create `CustomerRepository`

**Files:** Create `src/main/java/com/example/orders/repository/CustomerRepository.java`

- [ ] **Step 1: Write the repository**

```java
package com.example.orders.repository;

import com.example.orders.domain.Customer;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class CustomerRepository implements PanacheRepository<Customer> {
    // no custom methods — uses inherited findByIdOptional
}
```

### Task 2.5: Create `OrderRepository`

**Files:** Create `src/main/java/com/example/orders/repository/OrderRepository.java`

- [ ] **Step 1: Write the repository**

```java
package com.example.orders.repository;

import com.example.orders.domain.Order;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class OrderRepository implements PanacheRepository<Order> {

    public List<Order> findByCustomerId(Long customerId) {
        return list("customerId = ?1 order by createdAt desc", customerId);
    }
}
```

### Task 2.6: Create seed data

**Files:** Create `src/main/resources/import.sql`

- [ ] **Step 1: Write the seed script**

Hibernate runs `import.sql` after schema generation. Column names are the snake_case JPA names.

```sql
-- customers
INSERT INTO customers (id, name) VALUES (1, 'Demo');
INSERT INTO customers (id, name) VALUES (2, 'Empty');

-- orders for customer 1 (two orders, different timestamps so sort is observable)
INSERT INTO orders (id, customer_id, created_at, status, total_amount)
  VALUES (101, 1, '2026-04-10T12:00:00Z', 'PAID',    99.50);
INSERT INTO orders (id, customer_id, created_at, status, total_amount)
  VALUES (102, 1, '2026-04-15T09:30:00Z', 'SHIPPED', 42.00);
```

### Task 2.7: Write the repository test (TDD — red phase)

**Files:** Create `src/test/java/com/example/orders/repository/OrderRepositoryTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.example.orders.repository;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class OrderRepositoryTest {

    @Inject OrderRepository orders;

    @Test
    void findByCustomerId_returnsOrdersSortedByCreatedAtDesc() {
        List<Order> result = orders.findByCustomerId(1L);

        assertEquals(2, result.size(), "customer 1 should have 2 seeded orders");
        // 102 is newer than 101 → must come first under createdAt DESC
        assertEquals(102L, result.get(0).id);
        assertEquals(101L, result.get(1).id);
        assertEquals(OrderStatus.SHIPPED, result.get(0).status);
    }

    @Test
    void findByCustomerId_emptyCustomer_returnsEmptyList() {
        List<Order> result = orders.findByCustomerId(2L);

        assertTrue(result.isEmpty(), "customer 2 has no seeded orders");
    }

    @Test
    void findByCustomerId_unknownCustomer_returnsEmptyList() {
        List<Order> result = orders.findByCustomerId(999L);

        assertTrue(result.isEmpty(), "unknown customer id returns empty, not error");
    }
}
```

- [ ] **Step 2: Run the test (expect pass — entities+seed already wired in prior tasks)**

Because Tasks 2.1–2.6 already land the production code, this test should pass on first run. The TDD sequence here is "arrange the whole feature, then write the proving test" for the data layer — acceptable because entities don't have branching logic worth iterating on.

Run: `mvn test -Dtest=OrderRepositoryTest`
Expected: `Tests run: 3, Failures: 0, Errors: 0`.

If it fails: most likely cause is `import.sql` column names not matching the `@Column(name = ...)` values above. Verify `customer_id`, `created_at`, `total_amount`.

### Task 2.8: Commit Phase 2

- [ ] **Step 1: Stage and commit**

```bash
git add src/main/java/com/example/orders/domain/ \
        src/main/java/com/example/orders/repository/ \
        src/main/resources/import.sql \
        src/test/java/com/example/orders/repository/
git commit -m "$(cat <<'EOF'
feat: add Customer/Order domain model and Panache repositories

- Customer, Order (customer_id as FK column only), OrderStatus enum
- CustomerRepository, OrderRepository with findByCustomerId() sorted DESC
- import.sql seeds Customer(1, 'Demo') with 2 orders and Customer(2, 'Empty')
- OrderRepositoryTest covers seed, empty-customer, unknown-customer cases

Closes #3
Refs #1

Co-Authored-By: Claude Opus 4.7 (1M context) <noreply@anthropic.com>
EOF
)"
```

- [ ] **Step 2: Verify**

Run: `git log --oneline -3`
Expected: two new commits on top of the spec commit.

---

## Phase 3 — `OrderResource` happy path (Closes #4)

### Task 3.1: Create `CustomerNotFoundException`

**Files:** Create `src/main/java/com/example/orders/error/CustomerNotFoundException.java`

Introduced now (not in Phase 4) because `OrderResource` throws it. Phase 4 only adds the mapper.

- [ ] **Step 1: Write the exception**

```java
package com.example.orders.error;

public class CustomerNotFoundException extends RuntimeException {

    private final Long customerId;

    public CustomerNotFoundException(Long customerId) {
        super("No customer exists with id " + customerId);
        this.customerId = customerId;
    }

    public Long customerId() {
        return customerId;
    }
}
```

### Task 3.2: Create `OrderDTO`

**Files:** Create `src/main/java/com/example/orders/rest/dto/OrderDTO.java`

- [ ] **Step 1: Write the DTO**

```java
package com.example.orders.rest.dto;

import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderDTO(
        Long id,
        Long customerId,
        Instant createdAt,
        OrderStatus status,
        BigDecimal totalAmount
) {
    public static OrderDTO from(Order o) {
        return new OrderDTO(o.id, o.customerId, o.createdAt, o.status, o.totalAmount);
    }
}
```

### Task 3.3: Write `OrderResourceTest` (TDD — red phase)

**Files:** Create `src/test/java/com/example/orders/rest/OrderResourceTest.java`

- [ ] **Step 1: Write the failing tests**

Plain JUnit + Mockito — no `@QuarkusTest`. This keeps the unit test fast and proves `OrderResource` has no hidden dependencies on the container.

```java
package com.example.orders.rest;

import com.example.orders.domain.Customer;
import com.example.orders.domain.Order;
import com.example.orders.domain.OrderStatus;
import com.example.orders.error.CustomerNotFoundException;
import com.example.orders.repository.CustomerRepository;
import com.example.orders.repository.OrderRepository;
import com.example.orders.rest.dto.OrderDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderResourceTest {

    private final OrderRepository orderRepo = mock(OrderRepository.class);
    private final CustomerRepository customerRepo = mock(CustomerRepository.class);
    private final OrderResource resource = new OrderResource(orderRepo, customerRepo);

    @Test
    void returnsMappedDtos_whenCustomerHasOrders() {
        Customer c = new Customer(1L, "Demo");
        when(customerRepo.findByIdOptional(1L)).thenReturn(Optional.of(c));

        Order o1 = new Order();
        o1.id = 102L;
        o1.customerId = 1L;
        o1.createdAt = Instant.parse("2026-04-15T09:30:00Z");
        o1.status = OrderStatus.SHIPPED;
        o1.totalAmount = new BigDecimal("42.00");

        Order o2 = new Order();
        o2.id = 101L;
        o2.customerId = 1L;
        o2.createdAt = Instant.parse("2026-04-10T12:00:00Z");
        o2.status = OrderStatus.PAID;
        o2.totalAmount = new BigDecimal("99.50");

        when(orderRepo.findByCustomerId(1L)).thenReturn(List.of(o1, o2));

        List<OrderDTO> result = resource.listOrdersForCustomer(1L);

        assertEquals(2, result.size());
        assertEquals(102L, result.get(0).id());
        assertEquals(OrderStatus.SHIPPED, result.get(0).status());
        assertEquals(101L, result.get(1).id());
    }

    @Test
    void returnsEmptyList_whenCustomerExistsWithNoOrders() {
        when(customerRepo.findByIdOptional(2L)).thenReturn(Optional.of(new Customer(2L, "Empty")));
        when(orderRepo.findByCustomerId(2L)).thenReturn(List.of());

        List<OrderDTO> result = resource.listOrdersForCustomer(2L);

        assertTrue(result.isEmpty());
    }

    @Test
    void throwsCustomerNotFound_whenCustomerMissing() {
        when(customerRepo.findByIdOptional(999L)).thenReturn(Optional.empty());

        CustomerNotFoundException ex = assertThrows(
                CustomerNotFoundException.class,
                () -> resource.listOrdersForCustomer(999L));

        assertEquals(999L, ex.customerId());
    }
}
```

- [ ] **Step 2: Compile and run (expect compilation failure — `OrderResource` missing)**

Run: `mvn test -Dtest=OrderResourceTest`
Expected: compilation fails — `cannot find symbol: class OrderResource`.

### Task 3.4: Implement `OrderResource`

**Files:** Create `src/main/java/com/example/orders/rest/OrderResource.java`

- [ ] **Step 1: Write the resource**

```java
package com.example.orders.rest;

import com.example.orders.error.CustomerNotFoundException;
import com.example.orders.repository.CustomerRepository;
import com.example.orders.repository.OrderRepository;
import com.example.orders.rest.dto.OrderDTO;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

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
            @PathParam("customerId") @Min(1) Long customerId) {

        customers.findByIdOptional(customerId)
                 .orElseThrow(() -> new CustomerNotFoundException(customerId));

        return orders.findByCustomerId(customerId).stream()
                     .map(OrderDTO::from)
                     .toList();
    }
}
```

- [ ] **Step 2: Run tests — expect pass**

Run: `mvn test -Dtest=OrderResourceTest`
Expected: `Tests run: 3, Failures: 0, Errors: 0`.

- [ ] **Step 3: Run the full test suite — nothing else should regress**

Run: `mvn test`
Expected: all tests pass; should see `OrderRepositoryTest` (3) and `OrderResourceTest` (3).

### Task 3.5: Commit Phase 3

- [ ] **Step 1: Stage and commit**

```bash
git add src/main/java/com/example/orders/error/CustomerNotFoundException.java \
        src/main/java/com/example/orders/rest/ \
        src/test/java/com/example/orders/rest/OrderResourceTest.java
git commit -m "$(cat <<'EOF'
feat: add OrderResource GET /customers/{id}/orders (happy path)

- OrderResource with constructor injection, @Min(1), @Transactional
- OrderDTO record + static from(Order)
- CustomerNotFoundException (thrown; mapper comes next slice)
- Unit tests covering: returns mapped DTOs, empty list, throws on missing

Closes #4
Refs #1

Co-Authored-By: Claude Opus 4.7 (1M context) <noreply@anthropic.com>
EOF
)"
```

---

## Phase 4 — RFC 7807 error handling (Closes #5)

### Task 4.1: Create `ProblemDetails` record

**Files:** Create `src/main/java/com/example/orders/error/ProblemDetails.java`

- [ ] **Step 1: Write the record**

```java
package com.example.orders.error;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProblemDetails(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        List<Violation> violations
) {
    public record Violation(String field, String message) { }
}
```

`@JsonInclude(NON_NULL)` makes Jackson omit `violations` when it's null, so 404 and 500 bodies stay clean.

### Task 4.2: Create `ProblemDetailsFactory`

**Files:** Create `src/main/java/com/example/orders/error/ProblemDetailsFactory.java`

- [ ] **Step 1: Write the factory**

```java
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
```

### Task 4.3: Write `CustomerNotFoundMapperTest` (TDD — red)

**Files:** Create `src/test/java/com/example/orders/error/CustomerNotFoundMapperTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.example.orders.error;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.junit.jupiter.api.Test;

import java.net.URI;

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
```

- [ ] **Step 2: Run — expect compile failure (`CustomerNotFoundMapper` missing)**

Run: `mvn test -Dtest=CustomerNotFoundMapperTest`
Expected: compilation fails.

### Task 4.4: Implement `CustomerNotFoundMapper`

**Files:** Create `src/main/java/com/example/orders/error/CustomerNotFoundMapper.java`

- [ ] **Step 1: Write the mapper**

```java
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
```

- [ ] **Step 2: Run — expect pass**

Run: `mvn test -Dtest=CustomerNotFoundMapperTest`
Expected: green.

### Task 4.5: Write `ValidationExceptionMapperTest`

**Files:** Create `src/test/java/com/example/orders/error/ValidationExceptionMapperTest.java`

- [ ] **Step 1: Write the failing test**

```java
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
        when(uriInfo.getPath()).thenReturn("customers/-3/orders");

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
```

Note: the field name exposed on the wire is the last segment of the property path (`customerId`), not the full `listOrdersForCustomer.customerId`. The mapper must extract it.

- [ ] **Step 2: Run — expect compile failure**

Run: `mvn test -Dtest=ValidationExceptionMapperTest`
Expected: compilation fails.

### Task 4.6: Implement `ValidationExceptionMapper`

**Files:** Create `src/main/java/com/example/orders/error/ValidationExceptionMapper.java`

- [ ] **Step 1: Write the mapper**

```java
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
```

- [ ] **Step 2: Run — expect pass**

Run: `mvn test -Dtest=ValidationExceptionMapperTest`
Expected: green.

### Task 4.7: Write `GenericExceptionMapperTest`

**Files:** Create `src/test/java/com/example/orders/error/GenericExceptionMapperTest.java`

- [ ] **Step 1: Write the failing test**

```java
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
        when(uriInfo.getPath()).thenReturn("customers/42/orders");

        Response r = mapper.toResponse(new RuntimeException("DB down: secret connection string"));

        assertEquals(500, r.getStatus());
        ProblemDetails body = (ProblemDetails) r.getEntity();
        assertEquals("about:blank", body.type());
        assertEquals("Internal Server Error", body.title());
        assertEquals(500, body.status());
        assertEquals("An unexpected error occurred", body.detail());
        assertNull(body.violations());

        // Critical: body must NOT contain the exception class name or the exception message
        String bodyString = body.toString();
        assertFalse(bodyString.contains("RuntimeException"),
                "body must not leak the exception class name");
        assertFalse(bodyString.contains("DB down"),
                "body must not leak the original exception message");
    }
}
```

- [ ] **Step 2: Run — expect compile failure**

Run: `mvn test -Dtest=GenericExceptionMapperTest`
Expected: compilation fails.

### Task 4.8: Implement `GenericExceptionMapper`

**Files:** Create `src/main/java/com/example/orders/error/GenericExceptionMapper.java`

- [ ] **Step 1: Write the mapper**

```java
package com.example.orders.error;

import jakarta.inject.Inject;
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
        LOG.errorf(ex, "Unhandled exception at %s", uriInfo.getPath());
        ProblemDetails body = factory.internalError("/" + uriInfo.getPath());
        return Response.status(500)
                .type("application/problem+json")
                .entity(body)
                .build();
    }
}
```

The `LOG.errorf(ex, ...)` call keeps the full stack on the server side; the response body stays clean.

- [ ] **Step 2: Run — expect pass**

Run: `mvn test -Dtest=GenericExceptionMapperTest`
Expected: green.

### Task 4.9: Run the full suite + commit

- [ ] **Step 1: Full test run**

Run: `mvn test`
Expected: all 9 tests pass (3 repo + 3 resource + 3 mapper).

- [ ] **Step 2: Install (global CLAUDE.md rule)**

Run: `mvn install -DskipTests`
Expected: `BUILD SUCCESS`.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/example/orders/error/ProblemDetails.java \
        src/main/java/com/example/orders/error/ProblemDetailsFactory.java \
        src/main/java/com/example/orders/error/CustomerNotFoundMapper.java \
        src/main/java/com/example/orders/error/ValidationExceptionMapper.java \
        src/main/java/com/example/orders/error/GenericExceptionMapper.java \
        src/test/java/com/example/orders/error/
git commit -m "$(cat <<'EOF'
feat: add RFC 7807 problem+json error handling

- ProblemDetails record with nullable violations (omitted when null)
- ProblemDetailsFactory centralises type URIs and body construction
- Three @Provider mappers (generic erasure requires separate classes):
  - CustomerNotFoundMapper → 404 with detail from customerId()
  - ValidationExceptionMapper → 400 with violations array
  - GenericExceptionMapper → 500 with generic detail; logs full stack server-side

Mapper unit tests assert correct bodies and, for 500, absence of any
exception class name or original message in the response body.

Closes #5
Refs #1

Co-Authored-By: Claude Opus 4.7 (1M context) <noreply@anthropic.com>
EOF
)"
```

---

## Phase 5 — End-to-end integration tests (Closes #6)

### Task 5.1: Write `OrderResourceIT` — happy paths and standard errors

**Files:** Create `src/test/java/com/example/orders/rest/OrderResourceIT.java`

This file holds test cases 1–5. Case 6 (simulated 500) is added in Task 5.3 because it needs a mock injection helper.

- [ ] **Step 1: Write cases 1–5**

```java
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
        // abc cannot be coerced to Long → JAX-RS returns its own 404,
        // NOT our problem+json. Documented behaviour (spec §6 step 1).
        given().when().get("/customers/abc/orders")
               .then().statusCode(404);
    }
}
```

- [ ] **Step 2: Run the integration test**

Run: `mvn verify -Dit.test=OrderResourceIT`
Expected: all 5 cases pass.

If any fail:
- 404 / 400 bodies wrong → re-check mapper implementations (Phase 4 tests would have caught most things; a live failure points to `@Provider` registration or media-type issues)
- Sorted order wrong → verify `import.sql` timestamps
- `instance` path mismatch → `UriInfo.getPath()` returns the path without the leading slash; the mappers prepend `/` explicitly

### Task 5.2: Add `OrderResourceFailureIT` — simulated 500 failure

**Files:** Create `src/test/java/com/example/orders/rest/OrderResourceFailureIT.java`

Kept in a separate IT class so the `@InjectMock`s don't leak into the six happy/standard-error cases above. `quarkus-junit5-mockito` (Task 1.1) provides `@InjectMock` and automatic CDI bean replacement for the two repositories.

- [ ] **Step 1: Write the file**

```java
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
```

- [ ] **Step 2: Run both IT classes**

Run: `mvn verify`
Expected: 6 IT scenarios pass (5 from `OrderResourceIT` + 1 from `OrderResourceFailureIT`). All 9 unit tests still green. Total: 15.

If the `@InjectMock`s produce a CDI ambiguity, verify `quarkus-junit5-mockito` is in `pom.xml` and that `OrderRepository`/`CustomerRepository` remain `@ApplicationScoped`.

### Task 5.3: Full verification

- [ ] **Step 1: Run the full suite**

Run: `mvn verify`
Expected: 9 unit tests (phases 2–4) + 6 integration test cases = 15 green.

- [ ] **Step 2: Manual dev-mode sanity probe**

Run: `mvn quarkus:dev -Dquarkus.http.port=8081 > /tmp/quarkus-phase5.log 2>&1 &`
Wait ~10 seconds.

Run these curls and verify status codes:

```bash
curl -s -o /dev/null -w "200 expected: %{http_code}\n" http://localhost:8081/customers/1/orders
curl -s -o /dev/null -w "200 expected: %{http_code}\n" http://localhost:8081/customers/2/orders
curl -s -o /dev/null -w "404 expected: %{http_code}\n" http://localhost:8081/customers/999/orders
curl -s -o /dev/null -w "400 expected: %{http_code}\n" http://localhost:8081/customers/-1/orders
```

Stop dev mode: `pkill -f 'quarkus:dev' || true`.

### Task 5.4: Commit Phase 5

- [ ] **Step 1: Commit**

```bash
git add src/test/java/com/example/orders/rest/OrderResourceIT.java \
        src/test/java/com/example/orders/rest/OrderResourceFailureIT.java
git commit -m "$(cat <<'EOF'
test: add OrderResourceIT end-to-end integration tests

Covers all six scenarios from spec §8.2:
- 200 known customer returns seeded orders sorted DESC
- 200 known customer with no orders returns []
- 404 unknown customer returns problem+json
- 400 negative id returns problem+json with violations array
- 404 non-numeric id returns default route-mismatch 404 (documented)
- 500 forced via @InjectMock asserts problem+json with no class name
  or original message leaking into the body

Closes #6
Refs #1

Co-Authored-By: Claude Opus 4.7 (1M context) <noreply@anthropic.com>
EOF
)"
```

### Task 5.5: Close the epic

Epic #1's Definition of Done is fully satisfied once Phase 5 lands. GitHub doesn't auto-close epics when their scope checklist completes, so close it manually.

- [ ] **Step 1: Verify all children are closed**

Run: `gh issue list --repo tkobayas/myproject --state open`
Expected: nothing (or only issues unrelated to this epic).

- [ ] **Step 2: Close the epic with a closing comment**

```bash
gh issue close 1 --repo tkobayas/myproject --comment "All five child slices (#2–#6) landed; DoD fully satisfied. Spec at \`specs/2026-04-17-orders-by-customer-design.md\`, plan at \`plans/2026-04-17-orders-by-customer.md\`."
```

---

## Self-review notes

The author of this plan reviewed it against the spec (§1–§10) and verified:

- **Spec coverage:** every spec component (§5.1–§5.9) maps to a task. Every error shape (§7.1–§7.3) has a dedicated mapper task plus integration assertion. Every testing case (§8.1, §8.2) appears in the plan.
- **Naming consistency:** `findByCustomerId`, `CustomerNotFoundException.customerId()`, `OrderDTO.from(Order)`, the three mapper class names, and the `ProblemDetails.Violation` field names (`field`, `message`) all match between the plan and the spec.
- **No placeholders:** every step contains actual code, actual commands, or actual expected output. No `TBD`, `TODO`, `similar to`, or narrative-only instructions.
- **Non-goals (spec §2) stay out:** no pagination params added, no auth, no line items, no order CRUD, no correlation-id wiring.
- **Follow-up:** an earlier draft of Task 5.2 tried a nested `@QuarkusTest` inside `OrderResourceIT`. Rejected in self-review — that pattern is unreliable in Quarkus. The 500 case now lives in its own top-level `OrderResourceFailureIT` so the `@InjectMock`s don't bleed into the main IT.
