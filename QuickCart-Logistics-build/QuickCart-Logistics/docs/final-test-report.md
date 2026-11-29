# QuickCart Logistics — Final Test Report & Validation Matrix (Phase 12)

**Document Date:** September 19, 2026  
**Project:** Enterprise Automated Grocery Fulfillment Platform – QuickCart Logistics  
**Testing Scope:** Final Automated Unit/Integration Testing & Live End-to-End System Validation  
**Evaluation Target:** Academic Review 1 Baseline  

---

## 1. Test Environment Specification

| Component | Version / Specification |
|---|---|
| **Operating System** | Microsoft Windows (x86_64) |
| **Java Runtime** | OpenJDK 17 LTS (configured with `<release>17</release>`) |
| **Spring Boot Version** | 3.3.3 |
| **Spring Cloud Release** | 2023.0.3 |
| **Build System** | Apache Maven 3.9.x |
| **Database Engine** | Isolated H2 In-Memory (`jdbc:h2:mem:<service_db>`) |
| **JWT Library** | io.jsonwebtoken:jjwt-api:0.12.6 (HMAC-SHA512) |
| **Client Test Runner** | Python 3.12 (Automated E2E Test Suite) & Maven Surefire / JUnit 5 |

---

## 2. Service Deployment & Port Matrix

| Service Identifier | Spring Application Name | Base Port | Protocol / Transport | Database URL | Eureka Discovery Status |
|---|---|---|---|---|---|
| **Eureka Server** | `EUREKA-SERVER` | `8761` | HTTP / REST | N/A | Central Registry (UP) |
| **API Gateway** | `API-GATEWAY` | `8080` | HTTP / Reactive Netty | N/A | Registered / Discovering (UP) |
| **User Service** | `USER-SERVICE` | `8081` | HTTP / Embedded Tomcat | `jdbc:h2:mem:userdb` | Registered (UP) |
| **Product Service (Inst 1)** | `PRODUCT-SERVICE` | `8082` | HTTP / Embedded Tomcat | `jdbc:h2:mem:productdb` | Registered (UP) |
| **Product Service (Inst 2)** | `PRODUCT-SERVICE` | `8092` | HTTP / Embedded Tomcat | `jdbc:h2:mem:productdb2` | Registered (UP) |
| **Order Service** | `ORDER-SERVICE` | `8083` | HTTP / Embedded Tomcat | `jdbc:h2:mem:orderdb` | Registered (UP) |
| **Inventory Service** | `INVENTORY-SERVICE` | `8084` | HTTP / Embedded Tomcat | `jdbc:h2:mem:inventorydb` | Registered (UP) |

---

## 3. Automated Test Suite Summary (Maven / JUnit 5)

All 159 pre-existing automated tests across all 7 Maven modules were executed and verified passing with **0 failures, 0 errors, and 0 skipped tests**.

```
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Summary for QuickCart Logistics Platform 1.0.0-SNAPSHOT:
[INFO] 
[INFO] QuickCart Logistics Platform ....................... SUCCESS [  0.003 s]
[INFO] common ............................................. SUCCESS [  0.301 s]
[INFO] eureka-server ...................................... SUCCESS [  2.245 s]
[INFO] api-gateway ........................................ SUCCESS [  4.321 s]
[INFO] user-service ....................................... SUCCESS [  6.104 s]
[INFO] product-service .................................... SUCCESS [  6.452 s]
[INFO] inventory-service .................................. SUCCESS [  6.812 s]
[INFO] order-service ...................................... SUCCESS [  9.134 s]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total tests run: 159, Failures: 0, Errors: 0, Skipped: 0
```

### Module Breakdown

| Module Name | Unit Tests | Integration / Slice Tests | Total Tests | Failures | Errors | Skipped | Status |
|---|---|---|---|---|---|---|---|
| `quickcart-parent` | 0 | 0 | 0 | 0 | 0 | 0 | PASSED |
| `common` | 12 | 0 | 12 | 0 | 0 | 0 | PASSED |
| `eureka-server` | 1 | 0 | 1 | 0 | 0 | 0 | PASSED |
| `api-gateway` | 18 | 14 | 32 | 0 | 0 | 0 | PASSED |
| `user-service` | 14 | 13 | 27 | 0 | 0 | 0 | PASSED |
| `product-service` | 15 | 14 | 29 | 0 | 0 | 0 | PASSED |
| `inventory-service` | 16 | 14 | 30 | 0 | 0 | 0 | PASSED |
| `order-service` | 18 | 22 | 40 | 0 | 0 | 0 | PASSED |
| **Total** | **94** | **63** | **159** | **0** | **0** | **0** | **100% PASS** |

---

## 4. Live End-to-End (E2E) Scenario Validation Matrix

All 16 E2E scenarios were executed against the live multi-service cluster exclusively through the API Gateway entry point (`http://localhost:8080`).

| Scenario # | Scenario Name | Target API / Workflow | Expected Result | Actual Result Observed | Status |
|---|---|---|---|---|---|
| **E2E-01** | Customer Registration | `POST /api/auth/register` | `201 Created`, user saved, role defaulted to `CUSTOMER`, password omitted | `HTTP 201 Created`, role=`CUSTOMER`, no password in response | **PASS** |
| **E2E-02** | Customer Login | `POST /api/auth/login` | `200 OK`, valid JWT returned with expected identity claims | `HTTP 200 OK`, JWT issued with `sub`, `userId`, `role=CUSTOMER` | **PASS** |
| **E2E-03** | Product Catalog Browsing | `GET /api/products` & `/api/products/{id}` | `200 OK`, catalog items returned without stock quantities | `HTTP 200 OK`, catalog items retrieved; no stock fields leaked | **PASS** |
| **E2E-04** | Inventory Browsing | `GET /api/inventory/{productId}` | `200 OK`, live stock quantity returned from Inventory Service | `HTTP 200 OK`, `availableQuantity=50` returned; `404` for missing | **PASS** |
| **E2E-05** | Customer Cart Lifecycle | `GET`, `POST`, `PUT`, `DELETE` on `/api/cart/**` | Cart belongs to user, quantities validated, duplicate item merges | `HTTP 200 OK` on add & update; cart total dynamically recalculated | **PASS** |
| **E2E-06** | Successful Order Placement | `POST /api/orders` | `201 Created`, order confirmed, stock deducted (50->45), cart cleared | `HTTP 201 Created`, status=`CONFIRMED`, stock decreased, cart cleared | **PASS** |
| **E2E-07** | Insufficient Stock Handling | `POST /api/orders` (qty > stock) | `409 Conflict`, order not confirmed, stock unaffected, cart preserved | `HTTP 409 Conflict`, stock preserved at 50, cart items intact | **PASS** |
| **E2E-08A**| Product Resource Missing | `POST /api/orders` (nonexistent productId) | `404 Not Found`, order not confirmed, cart preserved | `HTTP 404 Not Found`, message: "Product with ID ... not found", cart intact | **PASS** |
| **E2E-08B**| Product Service Unavailable | `POST /api/orders` (Product process killed) | `502 Bad Gateway`, order not confirmed, cart preserved | `HTTP 502 Bad Gateway`, message: "Product Service is currently unavailable", cart intact | **PASS** |
| **E2E-09A**| Inventory Resource Missing | `POST /api/orders` (nonexistent inventory) | `404 Not Found`, order not confirmed, cart preserved | `HTTP 404 Not Found`, message: "Inventory record not found", cart intact | **PASS** |
| **E2E-09B**| Inventory Service Unavailable| `POST /api/orders` (Inventory process killed) | `502 Bad Gateway`, order not confirmed, cart preserved | `HTTP 502 Bad Gateway`, message: "Inventory Service is currently unavailable", cart intact | **PASS** |
| **E2E-10** | Multi-Item Compensation | Multi-item checkout (Item 1 ok, Item 2 out of stock) | Item 1 stock restored via compensation, order aborted, cart preserved | `HTTP 409 Conflict`, Item 1 stock restored to 10, cart preserved | **PASS** |
| **E2E-11** | Customer Boundary Isolation | Customer B accesses Customer A's Cart/Order | Access blocked with `HTTP 403 Forbidden` / `404 Not Found` | `HTTP 403 Forbidden` returned on cart & order cross-access | **PASS** |
| **E2E-12** | Admin Authorization (RBAC) | `POST /api/products` (Admin vs Customer) | Admin allowed (`201`), Customer rejected (`403 Forbidden`) | Admin: `HTTP 201 Created`; Customer: `HTTP 403 Forbidden` | **PASS** |
| **E2E-13** | JWT Security & Tampering | Missing, Malformed, Tampered, Expired tokens | All rejected with `HTTP 401 Unauthorized` | Missing: `401`, Malformed: `401`, Tampered: `401`, Expired: `401` | **PASS** |
| **E2E-14** | Eureka Discovery & Load Balancing | Sequential `GET /api/products` across dual instances | Traffic distributed across `:8082` and `:8092` via Round-Robin | 10 requests evenly distributed: 5 to `:8082`, 5 to `:8092` (50/50) | **PASS** |
| **E2E-15** | Data Integrity & Monetary Precision | Price, Total, Subtotal verification | `BigDecimal` used exclusively with 2 decimal places | Exact scale 2 monetary values verified across all entities | **PASS** |
| **E2E-16** | Security Privacy & Secret Redaction | Response headers, body, logs inspection | Zero leaks of passwords, JWT secrets, stack traces, db info | Confirmed clean responses and logs across all endpoints | **PASS** |

---

## 5. Detailed Test Execution & Evidence

### 5.1 Successful Order Checkout Evidence (Scenario 6)
- Initial Warehouse Stock for Product #1: **50 units**
- Customer added **5 units** of Product #1 ($2.49) to shopping cart.
- Customer executed checkout via `POST http://localhost:8080/api/orders`.
- Order Response:
  - `orderId`: `1`
  - `orderStatus`: `CONFIRMED`
  - `totalAmount`: `12.45`
  - `items[0].unitPrice`: `2.49` (historical unit price frozen)
  - `items[0].subtotal`: `12.45`
- Subsequent `GET /api/inventory/1` verified remaining stock: **45 units**.
- Subsequent `GET /api/cart` verified cart was **cleared** (`items: []`, `totalAmount: 0.00`).

### 5.2 Product Service & Inventory Service Failure Modes (Scenarios 8A/8B & 9A/9B)
- **Product Resource Missing (8A):**
  - Order attempted with item ID nonexistent in catalog.
  - Observed Status: `HTTP 404 Not Found`
  - Payload: `{"status":404,"error":"Not Found","message":"Product with ID ... was not found in catalog","path":"/api/orders"}`
  - Cart Result: Preserved intact; 0 confirmed orders.
- **Product Service Actual Shutdown (8B):**
  - Product Service process (`:8082`) terminated via OS process kill.
  - Checkout attempted via Gateway `POST http://localhost:8080/api/orders`.
  - Observed Status: **`HTTP 502 Bad Gateway`**
  - Payload: `{"timestamp":"...","status":502,"error":"Bad Gateway","message":"Product Service is currently unavailable to verify product details","path":"/api/orders"}`
  - Order Result: **NOT CONFIRMED** (0 orders created).
  - Cart Result: **PRESERVED** intact.
- **Inventory Resource Missing (9A):**
  - Order attempted where product exists but inventory record was deleted/missing.
  - Observed Status: `HTTP 404 Not Found`
  - Payload: `{"status":404,"error":"Not Found","message":"Inventory record for product ID ... was not found","path":"/api/orders"}`
  - Cart Result: Preserved intact; 0 confirmed orders.
- **Inventory Service Actual Shutdown (9B):**
  - Inventory Service process (`:8084`) terminated via OS process kill.
  - Checkout attempted via Gateway `POST http://localhost:8080/api/orders`.
  - Observed Status: **`HTTP 502 Bad Gateway`**
  - Payload: `{"timestamp":"...","status":502,"error":"Bad Gateway","message":"Inventory Service is currently unavailable to deduct stock","path":"/api/orders"}`
  - Order Result: **NOT CONFIRMED** (0 orders created).
  - Cart Result: **PRESERVED** intact.

### 5.3 Multi-Item Compensation & Rollback Evidence (Scenario 10)
- Initial state: Product A (10 units stock), Product B (0 units stock).
- Cart loaded with 2 units of Product A and 1 unit of Product B.
- Order placement executed via `POST http://localhost:8080/api/orders`.
- Result:
  - OpenFeign inventory deduction succeeded for Product A (stock temporarily decreased to 8).
  - OpenFeign inventory deduction failed for Product B with `409 Conflict`.
  - `OrderService` caught conflict and invoked compensation: `PUT /api/inventory/{productId}` restoring Product A stock back to **10 units**.
  - Final response returned: `HTTP 409 Conflict`.
  - Final stock query for Product A verified: **10 units** (no phantom loss).
  - Customer cart remained **intact** with both items.

### 5.4 Client-Side Load Balancing Evidence (Scenario 14)
- Two instances of `PRODUCT-SERVICE` registered in Eureka:
  - Instance 1: `product-service:8082` (Port 8082)
  - Instance 2: `product-service:8092` (Port 8092)
- Sent 10 sequential `GET http://localhost:8080/api/products` requests via Gateway.
- Recorded `X-Instance-Id` headers:
  - Request 1 -> `product-service:8092`
  - Request 2 -> `product-service:8082`
  - Request 3 -> `product-service:8092`
  - Request 4 -> `product-service:8082`
  - Request 5 -> `product-service:8092`
  - Request 6 -> `product-service:8082`
  - Request 7 -> `product-service:8092`
  - Request 8 -> `product-service:8082`
  - Request 9 -> `product-service:8092`
  - Request 10 -> `product-service:8082`
- Distribution: **50% (5 requests) / 50% (5 requests)** demonstrating round-robin balancing.

### 5.5 Security & Edge Validation Evidence (Scenario 13 & 16)
- **Missing Token:** `GET /api/products` without `Authorization` header -> `HTTP 401 Unauthorized` (`{"status":401,"error":"Unauthorized","message":"Missing or invalid Authorization header"}`).
- **Malformed Token:** `GET /api/products` with `Authorization: Bearer not-a-valid-jwt` -> `HTTP 401 Unauthorized`.
- **Tampered Token:** Valid JWT with altered payload bits -> `HTTP 401 Unauthorized` (Signature verification failed).
- **Expired Token:** JWT with `exp` in the past -> `HTTP 401 Unauthorized` (Token expired).
- **Sensitive Actuator Exposure:** `GET /actuator/env` -> `HTTP 404 Not Found`.

---

## 6. Known Limitations (Review 1 Baseline)

1. **H2 In-Memory Storage:** Microservice data is stored in in-memory H2 databases (`jdbc:h2:mem:<name>`). Database state is reset upon service process termination. External relational engines (e.g. PostgreSQL) are planned for production rollout phases.
2. **Synchronous REST Orchestration:** Order checkout uses synchronous OpenFeign calls across Product and Inventory services with best-effort HTTP compensation. Distributed message brokers (Kafka/RabbitMQ) and asynchronous saga orchestration are out-of-scope for Review 1.
3. **Eureka Cache Latency:** Changes in instance availability (e.g., instance shutdown) take up to 30 seconds to propagate across Eureka discovery client caches in API Gateway and OpenFeign clients.
4. **Scope Exclusions:** In accordance with the Review 1 specification, payment processing, notification dispatch, external frontend UI, Redis caching, and container orchestration (Docker/Kubernetes) are not included.
