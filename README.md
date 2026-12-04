# ShopStream – Distributed E-Commerce Platform

ShopStream is a Spring Boot microservices project built incrementally for the semester assignment.

## Architecture implemented so far

| Service | Responsibility | Data / infrastructure |
|---|---|---|
| `product-service` | Product CRUD and stock reservation | MySQL `product_db` |
| `order-service` | Creates orders, retrieves product prices, tracks order status | MySQL `order_db` |
| `notification-service` | Consumes order and inventory events; logs simulated customer emails | Logs only |
| `kafka` | Asynchronous communication | KRaft broker |
| `product-db` | Product persistence | MySQL 8 |
| `order-db` | Order persistence | MySQL 8 |

Each business service owns its data. `order-service` gets product information through the product REST API; it never queries the product database directly.

## Progress against the assignment

### Step 1 – Docker

- [x] Product REST API: create, read, update, delete and list products
- [x] Order API: `POST /orders` and `GET /orders/{id}`
- [x] Order service retrieves product prices through HTTP using `PRODUCT_SERVICE_URL`
- [x] Separate MySQL database containers and named volumes
- [x] Dockerfile for product-service and order-service
- [x] Docker Compose configuration and container environment variables
- [x] Container-to-container URLs use service names, not `localhost`

### Step 2 – Kafka

- [x] Single Kafka broker in KRaft mode
- [x] `order-events`, `inventory-events` and `product-events` topics, each configured with 3 partitions
- [x] JSON Kafka serialization/deserialization and event keys
- [x] `POST /orders` stores a `PENDING` order and publishes `OrderPlaced`
- [x] Product service consumes `OrderPlaced` in group `product-service`
- [x] Stock reservation is performed in a database transaction
- [x] Duplicate `OrderPlaced` events do not reserve stock twice
- [x] Product service publishes `StockReserved` or `StockRejected`
- [x] Order service consumes inventory results and changes the order to `CONFIRMED` or `REJECTED`
- [x] Order service publishes `OrderConfirmed` or `OrderRejected`
- [x] Notification service consumes both required topics and logs one simulated email for each final order status

The Step 1–2 checkboxes describe implemented code. Run the build and smoke-test commands below on a machine with Maven dependency access and Docker Desktop before treating the runtime checks as passed.

### Remaining steps

- [ ] Step 3 – Elasticsearch product search
- [ ] Step 4 – Redis carts, checkout and product caching
- [ ] Step 5 – Eureka, Config Server, Feign clients, API Gateway, load balancing and request ID filter

## Requirements

- Java 21
- Docker Desktop with Docker Compose
- Maven (or use the included Maven Wrapper)
- Internet access for the first Maven/Docker dependency downloads

## Build and test

From the repository root:

```bash
./mvnw clean test
```

On Windows PowerShell:

```powershell
.\mvnw.cmd clean test
```

The root Maven project aggregates all three services.

## Run the system

From the repository root:

```bash
docker compose up --build -d
docker compose ps
```

Follow the event flow:

```bash
docker compose logs -f order-service product-service notification-service
```

Stop containers without deleting data:

```bash
docker compose down
```

Stop and delete database/Kafka data (destructive):

```bash
docker compose down -v
```

## API endpoints

| Method | Endpoint | Service |
|---|---|---|
| POST | `http://localhost:8081/products` | Product |
| GET | `http://localhost:8081/products` | Product |
| GET | `http://localhost:8081/products/{id}` | Product |
| PUT | `http://localhost:8081/products/{id}` | Product |
| DELETE | `http://localhost:8081/products/{id}` | Product |
| POST | `http://localhost:8082/orders` | Order |
| GET | `http://localhost:8082/orders/{id}` | Order |

Health endpoints:

- `http://localhost:8081/actuator/health`
- `http://localhost:8082/actuator/health`

## End-to-end smoke test

After `docker compose up --build -d` finishes, run the automated PowerShell test from the repository root:

```powershell
.\\scripts\\smoke-test.ps1
```

It checks both a successful reservation (`PENDING` to `CONFIRMED`, stock decreases) and an insufficient-stock rejection (`PENDING` to `REJECTED`, stock remains unchanged).

You can also inspect the Kafka topics:

```powershell
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --list
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --describe --topic order-events
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --describe --topic inventory-events
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --describe --topic product-events
```

Create a product:

```powershell
$product = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8081/products" `
  -ContentType "application/json" `
  -Body '{"name":"Mechanical Keyboard","description":"RGB keyboard","category":"Electronics","price":89.99,"stock":10}'

$product
```

Create an order for two units (the request body is a JSON array):

```powershell
$order = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8082/orders" `
  -ContentType "application/json" `
  -Body ('[{"productId":' + $product.id + ',"quantity":2}]')

$order
```

The immediate response should have status `PENDING`. Kafka then carries the order to product-service, which reserves stock and publishes the inventory result. Check the final order status:

```powershell
Start-Sleep -Seconds 5
Invoke-RestMethod -Uri ("http://localhost:8082/orders/" + $order.id)
```

Expected final status: `CONFIRMED`.

Check that stock decreased by two:

```powershell
Invoke-RestMethod -Uri ("http://localhost:8081/products/" + $product.id)
```

Check the simulated email log:

```powershell
docker compose logs notification-service
```

## Kafka topics and message keys

| Topic | Events | Key |
|---|---|---|
| `order-events` | `OrderPlaced`, `OrderConfirmed`, `OrderRejected` | `orderId` |
| `inventory-events` | `StockReserved`, `StockRejected` | `orderId` |
| `product-events` | `ProductCreated`, `ProductUpdated`, `ProductDeleted` (implemented in Step 3) | `productId` |

All three topics are declared with `NewTopic` / `TopicBuilder` and three partitions. The notification service listens to both order and inventory topics, but sends its simulated email only for the final order status event to avoid sending two emails for the same order.

## Design notes

- The order service snapshots product name and unit price into its own order items when the order is created.
- Orders begin as `PENDING`; inventory reservation is asynchronous.
- The order service publishes `OrderPlaced` after its database transaction commits.
- Product stock changes and the processed-order idempotency record are saved in one transaction. The inventory result is published after that transaction commits.
- The product service records processed order IDs so a repeated `OrderPlaced` event cannot decrement stock twice.
- The notification service is intentionally a log-based email simulation; it does not connect to an external email provider.
