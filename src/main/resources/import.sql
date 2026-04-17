-- customers
INSERT INTO customers (id, name) VALUES (1, 'Demo');
INSERT INTO customers (id, name) VALUES (2, 'Empty');

-- orders for customer 1 (two orders, different timestamps so sort is observable)
INSERT INTO orders (id, customer_id, created_at, status, total_amount)
  VALUES (101, 1, '2026-04-10T12:00:00Z', 'PAID',    99.50);
INSERT INTO orders (id, customer_id, created_at, status, total_amount)
  VALUES (102, 1, '2026-04-15T09:30:00Z', 'SHIPPED', 42.00);
