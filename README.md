# ShopStream
## Distributed E-Commerce Platform

ShopStream is a distributed e-commerce platform built with Spring Boot microservices.

## Current implementation

### Step 1 – Docker (in progress)
- [x] Product service REST API (create, read, update, delete, list)
- [x] Product service MySQL database
- [x] Product service Dockerfile
- [x] Docker Compose foundation
- [ ] Order service and its separate MySQL database
- [ ] Order-to-product HTTP integration

## Technology
- Java 21
- Spring Boot 3.5.7
- Maven
- Spring Data JPA
- MySQL 8
- Docker Compose

## Folder structure
```text
ShopStream/
├── product-service/
│   ├── src/main/java/com/shopstream/product/
│   ├── src/main/resources/application.yml
│   ├── Dockerfile
│   └── pom.xml
├── docker-compose.yml
├── .gitignore
└── README.md
```

## Run with Docker

Open PowerShell in the ShopStream repository root:

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f product-service
```

Product API: `http://localhost:8081/products`  
Health check: `http://localhost:8081/actuator/health`

Stop the application:

```powershell
docker compose down
```

Stop and delete database data (destructive):

```powershell
docker compose down -v
```

## Product API

| Method | Endpoint | Description |
|---|---|---|
| POST | `/products` | Create product |
| GET | `/products` | List products |
| GET | `/products/{id}` | Get product |
| PUT | `/products/{id}` | Update product |
| DELETE | `/products/{id}` | Delete product |
| GET | `/actuator/health` | Health check |

Example request body:

```json
{
  "name": "Mechanical Keyboard",
  "description": "RGB mechanical keyboard with brown switches",
  "category": "Electronics",
  "price": 89.99,
  "stock": 50
}
```

## Important Docker networking note
Inside Docker, the product service connects to MySQL using the Compose service hostname `product-db`, never `localhost`. The local fallback in `application.yml` is only for running the application directly on the host.

## Development status
This ZIP contains the product-service foundation only. The remaining project requirements (order-service, Kafka, Elasticsearch, Redis, Spring Cloud, report and final integration) still need to be implemented and tested.
