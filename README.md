# ShopStream

## Distributed E-Commerce Platform

ShopStream is a distributed e-commerce platform developed using Spring Boot microservices. The project demonstrates a microservices architecture with asynchronous event-driven communication, service discovery, centralized configuration, distributed caching, and product search.

The application is containerized with Docker Compose and integrates Apache Kafka, MySQL, Elasticsearch, Redis, and Spring Cloud.

## Technology Stack

- **Java 21**
- **Spring Boot**
- **Spring Cloud**
- **Spring Cloud Gateway**
- **Spring Cloud Netflix Eureka**
- **Spring Cloud Config**
- **OpenFeign**
- **Apache Kafka** (KRaft mode)
- **MySQL**
- **Elasticsearch**
- **Redis**
- **Docker and Docker Compose**
- **Maven**

## Microservices

| Service | Responsibility |
|---|---|
| Product Service | Product management, inventory, and stock reservation |
| Order Service | Order creation and asynchronous order processing |
| Cart Service | Shopping cart management and checkout |
| Search Service | Product catalog indexing and search |
| Notification Service | Order status notifications |
| Discovery Server | Service registration and discovery using Eureka |
| Config Server | Centralized application configuration |
| API Gateway | Centralized client entry point and request routing |

Each business service manages its own data. Services communicate through REST APIs or asynchronous Kafka events rather than accessing one another's databases directly.

## Architecture

ShopStream uses a distributed microservices architecture.

### Communication

- REST APIs handle synchronous operations between services.
- Apache Kafka handles asynchronous communication.
- OpenFeign provides service-to-service HTTP communication using service discovery.
- Eureka registers services and enables service discovery.
- The API Gateway routes incoming requests to the appropriate services.

### Kafka Topics

| Topic | Producer | Purpose |
|---|---|---|
| `order-events` | Order Service | Order placement and final order status events |
| `inventory-events` | Product Service | Stock reservation results |
| `product-events` | Product Service | Product creation, update, and deletion events |

All three topics are configured with three partitions. Order and product identifiers are used as message keys to preserve event ordering for the same entity.

Stock reservation is implemented transactionally and idempotently to prevent duplicate order events from reducing inventory more than once.

### Data Storage

- **MySQL:** Persistent relational data for the product and order services.
- **Redis:** Shopping cart storage and product read caching.
- **Elasticsearch:** Searchable product catalog maintained through Kafka events.

## Project Status

All five project steps have been implemented.

- [x] **Step 1 – Docker:** Containerized product and order services, separate MySQL databases, Dockerfiles, and Docker Compose configuration.
- [x] **Step 2 – Kafka:** Kafka broker in KRaft mode, event producers and consumers, asynchronous order processing, stock reservation, and idempotency.
- [x] **Step 3 – Elasticsearch:** Product event synchronization, product indexing, and catalog search.
- [x] **Step 4 – Redis:** Shopping cart storage, cart expiration, checkout integration, and product caching.
- [x] **Step 5 – Spring Cloud:** Eureka service discovery, centralized configuration, OpenFeign clients, API Gateway routing, and request tracing.

## Running the Application

Docker Desktop and Docker Compose must be installed and running.

From the project root directory, execute:

```bash
docker compose up --build -d
```

To inspect running containers:

```bash
docker compose ps
```

To view application logs:

```bash
docker compose logs -f
```

To stop the application:

```bash
docker compose down
```

The API Gateway is the public entry point to the application. Other application services communicate through the internal Docker network.

## API Gateway Routes

| Route | Destination |
|---|---|
| `/api/products/**` | Product Service |
| `/api/orders/**` | Order Service |
| `/api/carts/**` | Cart Service |
| `/api/search/**` | Search Service |

The gateway uses Spring Cloud load-balanced service routes and a custom global filter to generate and log an `X-Request-Id` header.

## Testing

The project includes a smoke-test script:

```powershell
.\scripts\smoke-test.ps1
```

The verified smoke tests cover:

- Successful product creation.
- Successful order processing and stock reservation.
- Order confirmation after inventory reservation.
- Insufficient-stock rejection.
- Prevention of incorrect stock deduction when an order is rejected.

Additional integration checks were performed for the search functionality, cart operations, checkout, and application deployment.

### Latest Order Processing Results

| Test | Result | Expected behavior |
|---|---|---|
| Successful reservation | PASS | Order becomes `CONFIRMED`; stock decreases by the requested quantity |
| Insufficient stock | PASS | Order becomes `REJECTED`; stock remains unchanged |

Both Step 1–2 end-to-end smoke tests passed.

## Repository Structure

The repository is organized into separate service directories, with shared configuration, Docker Compose orchestration, and testing scripts.

```text
ShopStream/
├── product-service/
├── order-service/
├── cart-service/
├── search-service/
├── notification-service/
├── discovery-server/
├── config-server/
├── api-gateway/
├── config-repo/
├── scripts/
├── docker-compose.yml
├── pom.xml
└── README.md
```

## Author

Szabó Flóra

## Course

Semester Project – Distributed E-Commerce Platform