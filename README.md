# ShopStream
## Distributed E-Commerce Platform

ShopStream is a distributed e-commerce platform built with Spring Boot microservices.

## Current implementation

### Step 1 – Docker
- [x] Product service REST API (create, read, update, delete, list)
- [x] Product service with its own MySQL database
- [x] Order service with POST /orders and GET /orders/{id}
- [x] Order service retrieves product details/prices over HTTP
- [x] Order service with its own MySQL database
- [x] Dockerfiles and Docker Compose
- [ ] Kafka event-driven order confirmation
- [ ] Elasticsearch product search
- [ ] Redis shopping carts and caching
- [ ] Spring Cloud discovery, config and gateway

## Technology
- Java 21
- Spring Boot 3.5.7
- Maven
- Spring Data JPA
- MySQL 8
- Docker Compose

## Run

From the repository root:

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f order-service
```

Product API: `http://localhost:8081/products`  
Order API: `http://localhost:8082/orders`  
Product health: `http://localhost:8081/actuator/health`  
Order health: `http://localhost:8082/actuator/health`

Stop:

```powershell
docker compose down
```

Stop and delete database data (destructive):

```powershell
docker compose down -v
```

## Product API

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/products` | Create product |
| GET | `/products` | List products |
| GET | `/products/{id}` | Get product |
| PUT | `/products/{id}` | Update product |
| DELETE | `/products/{id}` | Delete product |

Example product request:

```json
{
  "name": "Mechanical Keyboard",
  "description": "RGB mechanical keyboard with brown switches",
  "category": "Electronics",
  "price": 89.99,
  "stock": 50
}
```

## Order API

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/orders` | Create an order from product IDs and quantities |
| GET | `/orders/{id}` | Retrieve an order |

Example order request body (a JSON array):

```json
[
  { "productId": 1, "quantity": 2 },
  { "productId": 2, "quantity": 1 }
]
```

Order service calls product service using `PRODUCT_SERVICE_URL`. Docker Compose sets it to `http://product-service:8081`; the container never uses `localhost` to reach another container.

Order items store product name and unit-price snapshots at the time the order is created.

## Architecture notes

Each business service owns its database. Product service uses `product_db`; order service uses `order_db`. No service reads another service's database. The order service gets product information through the product REST API.

This repository is being developed incrementally. The remaining Kafka, Elasticsearch, Redis and Spring Cloud requirements are not yet implemented.
