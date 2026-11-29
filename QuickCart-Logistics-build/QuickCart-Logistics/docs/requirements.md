# Enterprise Automated Grocery Fulfillment Platform – QuickCart Logistics
## Problem Analysis and Requirement Specification Document (Academic Review 1)

**Course:** Service Oriented Architecture (SOA), Programming and Microservices  
**System Name:** QuickCart Logistics  
**Architecture Baseline:** Java 17 LTS, Spring Boot 3.3.3, Spring Cloud 2023.0.3, Maven Multi-Module, REST APIs  
**Document Status:** Complete Specification (Review 1 Baseline)

---

## 1. Project Overview

**QuickCart Logistics** is an enterprise-grade automated grocery fulfillment platform engineered using modern Service-Oriented Architecture (SOA) and Microservice design principles. In the rapid grocery delivery domain, speed, data accuracy, and system resilience are paramount. QuickCart Logistics automates inventory tracking, shopping cart aggregation, and multi-item order fulfillment across distributed dark stores.

The platform is designed to replace traditional monolithic retail architectures with loosely coupled, independently scalable, and domain-bounded microservices. This document provides the comprehensive problem analysis, business domain requirements, functional specifications, system workflows, and architectural governance for Academic Review 1.

---

## 2. Business Background

The modern online grocery fulfillment sector operates under unique, high-stress operational conditions:
- **Hyper-Local Dark Stores:** Fulfillment takes place in distributed, localized micro-warehouses (dark stores) catering to dense urban delivery perimeters within short timeframes.
- **High-Frequency Cart Operations:** Unlike standard e-commerce, grocery shoppers perform rapid, repeated additions, updates, and removals of small-ticket items (e.g., milk, eggs, fresh vegetables) in a single browsing session.
- **Rapid Stock Turnover & Perishability:** Grocery inventory consists of perishable goods with limited shelf lives. Overbooking stock or advertising stale inventory directly results in spoiled products, order cancellations, and operational loss.
- **Peak Shopping Hours:** Grocery shopping exhibits extreme traffic spikes during morning (07:00 – 09:30) and evening (17:30 – 21:00) hours.
- **Zero-Tolerance Order Fulfillment:** Orders must strictly validate real-time stock at the instant of checkout. An item cannot be promised to a customer if the warehouse stock has already been allocated to another concurrent order.

---

## 3. Problem Statement

If an enterprise grocery fulfillment platform is implemented as a **tightly coupled monolithic architecture**, severe technical and business failures arise:

1. **Single Point of Failure (Cascading Outages):** In a monolith, high traffic or an uncaught exception in the product browsing module can exhaust the thread pool or CPU, crashing the entire application and blocking order checkout and user login.
2. **Database Contention & Row-Level Lock Bottlenecks:** Frequent cart modifications and continuous catalog queries compete for locks against order write transactions on a single centralized database schema, resulting in high latency and query timeouts during flash sales or peak hours.
3. **Inflexible and Costly Scaling:** Monolithic systems require scaling the entire application stack even if only the Product Catalog or Inventory service experiences high demand.
4. **Rigid Release Cycles & Deployment Risk:** A minor fix or enhancement in inventory deduction logic requires redeploying the entire enterprise codebase, creating high regression risks and scheduled downtime.
5. **Coupled Domain Boundaries:** Without clear physical boundaries, business logic for inventory reservations, cart manipulation, and user authentication becomes interwoven, making maintainability, automated testing, and code auditing exceedingly difficult.

---

## 4. Proposed Solution

QuickCart Logistics resolves these limitations through a **decoupled, microservices-based SOA pattern**:
- **Domain Decomposition:** The application is split into four distinct business microservices (`User Service`, `Product Service`, `Order Service`, `Inventory Service`), each owning its domain logic and isolated in-memory relational schema (Database-per-Service pattern).
- **Service Discovery (Netflix Eureka):** Microservices dynamically register their network locations with Eureka Server (`eureka-server`), eliminating hardcoded IP addresses and enabling elastic instance scaling.
- **Centralized API Gateway (Spring Cloud Gateway):** A single unified reverse-proxy entry point (`api-gateway`) manages external request routing, client-side load balancing (`lb://`), and security validation.
- **Synchronous Declarative Inter-Service REST:** The `Order Service` coordinates with `Inventory Service` over HTTP REST using Spring Cloud OpenFeign to validate and decrement stock during checkout via a consistency-aware, failure-safe order workflow.
- **Stateless Authentication:** JSON Web Tokens (JWT) authenticate user requests without server-side session affinity, allowing seamless horizontal scaling.

---

## 5. Project Objectives

The QuickCart Logistics platform is engineered to fulfill eight core architectural objectives:

1. **Modularity:** Ensure strict boundary isolation where each microservice can be developed, compiled, tested, and upgraded independently.
2. **Scalability:** Allow high-traffic services (such as `Product Service` and `Order Service`) to scale horizontally across multiple instances without modifying other services.
3. **Maintainability:** Implement clean 7-layer architecture (`controller`, `service`, `repository`, `entity`, `dto`, `exception`, `config`) within each business module.
4. **Security:** Protect sensitive APIs using stateless JWT authentication, password hashing (BCrypt), and role-based endpoint authorization.
5. **Service Discovery:** Eliminate hardcoded service URLs using automated registration and heartbeat-based discovery via Netflix Eureka.
6. **Load Balancing:** Distribute client traffic seamlessly across healthy service instances using Spring Cloud Gateway and client-side discovery load balancing.
7. **Reliable Inventory Management:** Guarantee that stock levels cannot become negative, preventing overselling and phantom inventory orders.
8. **Deterministic Order Processing:** Enforce consistent cart-to-order transition workflows with strict validation of stock availability before finalizing order confirmation.

---

## 6. Scope of the Project

### 6.1 In-Scope (Review 1 Baseline & Implementation Phasing)
- **User Service:** User registration, credential authentication, JWT token issuance, and profile retrieval.
- **Product Service:** Full CRUD management of grocery products and categories.
- **Order Service:** Shopping cart lifecycle management (add, update, view, remove items) and order placement orchestra- **Inventory Service:** Real-time stock queries, validated stock deduction, restock replenishment, and out-of-stock validation.
- **Eureka Server:** Centralized service registry, instance heartbeat monitoring, and service discovery dashboard.
- **API Gateway:** Centralized client entry point (port `8080`), route forwarding via `lb://` URI predicates, and gateway security filtering.
- **Stateless Security:** JWT creation, signature verification, and Role-Based Access Control (`CUSTOMER`, `ADMIN`).
- **REST Communication:** Synchronous HTTP communication using Spring Cloud OpenFeign between Order Service and Inventory Service.
- **Automated Verification:** Unit testing, integration testing, failure scenario testing, and end-to-end API validation.

### 6.2 Out-of-Scope (Strictly Excluded to Prevent Scope Creep in Academic Review 1)
- External third-party payment gateway integration (Stripe, Razorpay, PayPal).
- Real-time GPS delivery fleet tracking and driver logistics routing.
- Asynchronous message brokers and event streaming (Apache Kafka, RabbitMQ).
- Distributed cache infrastructure (Redis, Memcached).
- Container orchestration platforms (Kubernetes, Docker Swarm, Docker Compose).
- Automated SMS/Email push notification services.
- Machine Learning recommendation engines.
- Distributed tracing platforms (Zipkin, Jaeger, OpenTelemetry).
- Frontend web applications (React, Angular, Vue) or mobile apps (Android, iOS). All endpoints are consumed via REST APIs.

---

## 7. Stakeholders

| Stakeholder | Category | Interest / Operational Role |
|-------------|----------|-----------------------------|
| **Customers** | End-User | Search grocery items, maintain cart, place orders, and track fulfillment status. |
| **Store Administrators** | Business Operations | Manage catalog items, update prices, adjust inventory stock levels, audit orders. |
| **Inventory / Store Staff** | Dark Store Fulfillment | Monitor warehouse stock levels, execute replenishment, handle out-of-stock items. |
| **System Administrators** | Infrastructure / IT | Monitor service health, inspect Eureka registry, verify API gateway routing. |
| **Development & Review Team** | Academic Evaluation | Assess microservice decoupling, REST contracts, code quality, and test coverage. |

---

## 8. User Roles and Responsibilities

The system defines two primary actors enforced via Role-Based Access Control (RBAC):

### 8.1 CUSTOMER Role
- Register a new customer account.
- Authenticate with email/password to obtain a stateless JWT token.
- Query active grocery products and categories through the catalog API.
- Add items to personal shopping cart, update quantities, and clear cart.
- Execute checkout to convert cart into a confirmed order.
- View personal order history and order fulfillment status.
- *Restriction:* Cannot create, update, or delete products; cannot modify raw inventory stock.

### 8.2 ADMIN Role
- Authenticate to obtain an administrative JWT token.
- Execute full Product Catalog CRUD (Add new products, modify prices, update categories, delete/deactivate items).
- Direct inventory control: Query all stock levels and replenish warehouse inventory.
- View and audit system-wide orders across all customer accounts.
- Manage user profiles and role assignments.

---

## 9. Functional Requirements

| Requirement ID | Requirement Name | Responsible Service | Detailed Expected Behavior |
|---|---|---|---|
| **FR-01** | User Registration | `user-service` | Accepts user details (name, email, password, role), validates input constraints, hashes password via BCrypt, and persists new user record with unique email constraint. |
| **FR-02** | User Login | `user-service` | Validates submitted credentials against stored hashed password; returns HTTP 200 with JWT token upon success, or HTTP 401 on bad credentials. |
| **FR-03** | JWT Authentication | `user-service` / `api-gateway` | Generates cryptographically signed JWT containing `userId`, `email`, `role`, and expiration timestamp; validates token signatures on protected routes. |
| **FR-04** | Product Creation | `product-service` | Allows `ADMIN` users to register new grocery items with name, category, and price metadata; returns HTTP 201 Created. |
| **FR-05** | Product Retrieval | `product-service` | Publicly accessible endpoint returning single product by ID or paginated list of active grocery products with current pricing and categories. |
| **FR-06** | Product Update | `product-service` | Allows `ADMIN` users to modify product attributes (name, category, price); returns updated entity with HTTP 200. |
| **FR-07** | Product Deletion | `product-service` | Allows `ADMIN` users to remove a product record from the catalog; returns HTTP 204 No Content. |
| **FR-08** | Cart Item Addition | `order-service` | Adds specified `productId` and `quantity` to the user's active cart; validates positive non-zero quantity. |
| **FR-09** | Cart Retrieval | `order-service` | Returns the authenticated user's current shopping cart contents, itemized unit prices, and computed total cart value. |
| **FR-10** | Cart Quantity Update | `order-service` | Modifies the requested quantity of an existing line item in the customer's cart. |
| **FR-11** | Cart Item Removal | `order-service` | Deletes a specific line item from the active cart or completely clears the user's cart session. |
| **FR-12** | Order Placement | `order-service` | Converts active cart into an order: validates stock with `inventory-service` via OpenFeign, requests stock deduction, persists order record as `CONFIRMED`, and empties cart. |
| **FR-13** | Order Retrieval | `order-service` | Retrieves historical order details by `orderId` for the authenticated customer or all orders for `ADMIN`. |
| **FR-14** | Inventory Availability Checking | `inventory-service` | Exposes REST endpoint for `order-service` to check whether `available_quantity >= requested_quantity` for a given `productId`. |
| **FR-15** | Inventory Stock Deduction | `inventory-service` | Decrements `available_quantity` by ordered quantity upon checkout in local transaction and updates `last_updated` timestamp. |
| **FR-16** | Insufficient Inventory Handling | `order-service` / `inventory-service` | Rejects order placement with HTTP 400 Bad Request if requested stock exceeds availability; aborts order creation without altering inventory levels. |
| **FR-17** | Service Registration | `eureka-server` + All | All microservices and API Gateway register their host, port, and service ID (`USER-SERVICE`, etc.) with Eureka Server upon startup. |
| **FR-18** | Service Discovery | `eureka-server` + Clients | Clients dynamically query Eureka registry to resolve service names into active IP:Port instances for inter-service communication. |
| **FR-19** | API Gateway Request Routing | `api-gateway` | Intercepts all external client traffic on port `8080` and forwards requests to downstream microservices based on URL path predicates. |
| **FR-20** | Load Balancing | `api-gateway` / `order-service` | Distributes incoming HTTP requests across multiple registered instances of a microservice using client-side load balancing (`lb://`). |
| **FR-21** | Standardized Error Handling | All Microservices | Implements `@ControllerAdvice` global exception handling returning consistent error payloads (`timestamp`, `status`, `error`, `message`, `path`). |
| **FR-22** | Testing and Validation | All Modules | Provides automated unit tests (JUnit 5 + Mockito), MockMvc integration tests, and end-to-end API scenario tests. |

---

## 10. Non-Functional Requirements

| Quality Attribute | Non-Functional Requirement Specification |
|---|---|
| **Security** | Passwords must be hashed using BCrypt. Sensitive routes require `Authorization: Bearer <JWT>` header. Passwords are never returned in response payloads. Secrets are externalized. |
| **Scalability** | All microservices are stateless, allowing horizontal replication of any business service behind Eureka and the API Gateway without session loss. |
| **Availability** | Eureka Server maintains heartbeat checks (30s interval); degraded or crashed service instances are automatically evicted from the active routing registry. |
| **Performance** | In-memory H2 database indexing and direct REST communication keep inter-service roundtrip latency under 100ms for cart and order transactions. |
| **Maintainability** | Strict separation of concerns following 7-layer architecture (`controller`, `service`, `repository`, `entity`, `dto`, `exception`, `config`). |
| **Reliability** | Validated inventory deduction ensures consistent state transitions; failed checkouts do not leak or miscount inventory. |ory. |
| **Modularity** | Maven multi-module parent POM manages dependency versions centrally while keeping each microservice physically decoupled. |
| **Fault Isolation** | A crash or failure in `product-service` does not compromise already placed orders in `order-service` or user data in `user-service`. |
| **Observability** | Spring Boot Actuator endpoints (`/actuator/health`, `/actuator/info`, `/actuator/routes`) expose runtime health and gateway route status. |
| **Data Consistency** | Strict Database-per-Service isolation; cross-service data changes are coordinated through explicit REST contracts. |
| **Testability** | High unit testability achieved via dependency injection and Mockito mocking; integration testability via Spring Boot Test slices and MockMvc. |

---

## 11. Microservice Responsibilities

| Microservice | Port | Primary Responsibility | Managed Data Entities | Primary REST Endpoints |
|---|---|---|---|---|
| **Eureka Server** | `8761` | Service Registry & Health Monitoring | Microservice instance metadata, lease renewals | `GET /eureka/apps`, `GET /eureka/apps/{appId}` |
| **API Gateway** | `8080` | Unified Entry Point, Routing & Load Balancing | Route predicates, gateway filters | `GET, POST, PUT, DELETE /api/**` |
| **User Service** | `8081` | User Account & Authentication Management | `User` (Credentials, Role, Profile) | `POST /api/auth/register`<br>`POST /api/auth/login`<br>`GET /api/users/{id}` |
| **Product Service** | `8082` | Grocery Catalog & Category Management | `Product`, `Category` | `GET /api/products`<br>`POST /api/products`<br>`GET /api/products/{id}`<br>`PUT /api/products/{id}`<br>`DELETE /api/products/{id}` |
| **Order Service** | `8083` | Shopping Cart Management & Order Placement | `Cart`, `CartItem`, `Order`, `OrderItem` | `GET /api/cart`<br>`POST /api/cart/items`<br>`DELETE /api/cart/items/{id}`<br>`POST /api/orders/checkout`<br>`GET /api/orders/{id}` |
| **Inventory Service** | `8084` | Authoritative Warehouse Stock Tracking & Deduction | `Inventory`, `Stock` | `GET /api/inventory/{productId}`<br>`POST /api/inventory/deduct`<br>`POST /api/inventory/replenish` |

---

## 12. Data Requirements

### 12.1 User Data Model (`user-service`)
- `user_id` (Long, Primary Key, Auto-incremented)
- `name` (String, Not Null, Max 100 chars)
- `email` (String, Not Null, Unique, Valid Email Format)
- `password` (String, Not Null, BCrypt Hashed)
- `role` (Enum: `CUSTOMER`, `ADMIN`, Not Null)

### 12.2 Product Data Model (`product-service`)
- `product_id` (Long, Primary Key, Auto-incremented)
- `name` (String, Not Null, Max 150 chars)
- `category` (String, Not Null, e.g., Dairy, Produce, Bakery, Beverages)
- `price` (BigDecimal, Not Null, Precision 10, Scale 2, Positive)

> **Architectural Clarification on Stock Quantity:**  
> *"The original business data specification includes `stock_quantity` with the Product data. In the microservice implementation, live stock quantity is operationally owned and maintained by Inventory Service to avoid duplicated inventory state. Product Service remains responsible for catalog/product information, while Inventory Service is the authoritative source for availability."*

### 12.3 Cart & CartItem Data Model (`order-service`)
- **Cart:**
  - `cart_id` (Long, Primary Key)
  - `user_id` (Long, Not Null, Unique per active user)
  - `items` (List<CartItem>, One-to-Many relationship)
  - `total_cart_amount` (BigDecimal, Computed sum of item subtotals)
- **CartItem:**
  - `cart_item_id` (Long, Primary Key)
  - `product_id` (Long, Not Null)
  - `product_name` (String, Not Null)
  - `unit_price` (BigDecimal, Not Null)
  - `quantity` (Integer, Not Null, Min = 1)
  - `subtotal` (BigDecimal, `unit_price * quantity`)

### 12.4 Order & OrderItem Data Model (`order-service`)
- **Order:**
  - `order_id` (Long, Primary Key, Auto-incremented)
  - `user_id` (Long, Not Null, Foreign identifier)
  - `total_amount` (BigDecimal, Not Null, Total purchase amount)
  - `order_status` (Enum: `CREATED`, `CONFIRMED`, `CANCELLED`, `FULFILLED`)
  - `created_at` (LocalDateTime, Not Null, Timestamp of order placement)
  - `order_items` (List<OrderItem>, One-to-Many relationship)
- **OrderItem:**
  - `order_item_id` (Long, Primary Key, Auto-incremented)
  - `product_id` (Long, Not Null)
  - `product_name` (String, Not Null)
  - `unit_price` (BigDecimal, Not Null)
  - `quantity` (Integer, Not Null)

### 12.5 Inventory Data Model (`inventory-service`)
- `inventory_id` (Long, Primary Key, Auto-incremented)
- `product_id` (Long, Not Null, Unique identifier corresponding to Product)
- `available_quantity` (Integer, Not Null, Must be >= 0)
- `last_updated` (LocalDateTime, Not Null, Timestamp of last stock modification)

---

## 13. System Workflows

### Workflow A: User Registration
```
Client ----[POST /api/auth/register (UserDTO)]----> API Gateway (:8080)
                                                          |
                                      (Route to USER-SERVICE)
                                                          v
                                                  User Service (:8081)
                                                          |
                      [Validate Email uniqueness & hash password with BCrypt]
                                                          |
                                             [Save User in UserDB]
                                                          |
Client <-----------[HTTP 201 Created (UserResponseDTO)]---+
```

### Workflow B: User Login and JWT Generation
```
Client ----[POST /api/auth/login (AuthRequest)]----> API Gateway (:8080)
                                                          |
                                      (Route to USER-SERVICE)
                                                          v
                                                  User Service (:8081)
                                                          |
                           [Verify email & compare BCrypt password hash]
                                                          |
                       [Generate signed JWT with userId, email, role, exp]
                                                          |
Client <-----------[HTTP 200 OK (AuthResponse {token})]---+
```

### Workflow C: Product Management (Admin CRUD)
```
Admin Client ----[POST/PUT/DELETE /api/products + JWT]----> API Gateway (:8080)
                                                                 |
                                             (Route to PRODUCT-SERVICE)
                                                                 v
                                                        Product Service (:8082)
                                                                 |
                                            [Verify ADMIN Role & Validate DTO]
                                                                 |
                                              [Persist / Update in ProductDB]
                                                                 |
Admin Client <--------[HTTP 200/201/204 + ProductDTO]------------+
```

### Workflow D: Add Product to Cart
```
Customer ----[POST /api/cart/items (productId, qty) + JWT]----> API Gateway (:8080)
                                                                     |
                                                 (Route to ORDER-SERVICE)
                                                                     v
                                                            Order Service (:8083)
                                                                     |
                                            [Extract userId from JWT, fetch active Cart]
                                                                     |
                                             [Fetch Product details & update line items]
                                                                     |
Customer <----------------[HTTP 200 OK (CartDTO)]--------------------+
```

### Workflow E: Order Placement & Validated Inventory Deduction
```
Customer ----[POST /api/orders/checkout + JWT]-------------> API Gateway (:8080)
                                                                   |
                                               (Route to ORDER-SERVICE)
                                                                   v
                                                          Order Service (:8083)
                                                                   |
                                                      [Validate active Cart for user]
                                                                   |
                                      +----------------------------+----------------------------+
                                      |                                                         |
                           (1. OpenFeign GET /api/products/{id})             (2. OpenFeign GET /api/inventory/{id})
                                      |                                                         |
                                      v                                                         v
                            Product Service (:8082)                                   Inventory Service (:8084)
                                      |                                                         |
                             [Return Price & Name]                                      [Return Available Stock]
                                      |                                                         |
                                      +----------------------------+----------------------------+
                                                                   |
                                             3. OpenFeign POST /api/inventory/deduct
                                             (items: productId, qty)
                                                                   |
                                                                   v
                                                        Inventory Service (:8084)
                                                                   |
                                             +---------------------+---------------------+
                                             |                                           |
                                      (Stock Sufficient)                         (Stock Insufficient)
                                             |                                           |
                              [Decrement available_quantity in Local TX]                 |
                              [Update last_updated timestamp]                            |
                              [Return HTTP 200 OK]                       [Return HTTP 400 Insufficient Stock]
                                             |                                           |
                                             v                                           v
                                   Order Service (:8083)                       Order Service (:8083)
                                             |                                           |
                                  [Create Order as CONFIRMED]                 [Abort Order placement]
                                  [Clear User Cart]                           [Order NOT confirmed]
                                  [Return HTTP 201 Created]                  [Return HTTP 400 Bad Request]
                                             |                                           |
Customer <-----------------------------------+-------------------------------------------+
```

### Workflow F: Inventory Validation and Stock Replenishment
```
Admin / OrderService ----[GET /api/inventory/{id} OR POST /api/inventory/replenish]----> API Gateway
                                                                                             |
                                                                         (Route to INVENTORY-SERVICE)
                                                                                             v
                                                                                  Inventory Service (:8084)
                                                                                             |
                                                                               [Query / Update Stock]
                                                                                             |
Caller <-----------------------[HTTP 200 OK (InventoryDTO)]----------------------------------+
```

### Workflow G: Service Registration & Discovery (Eureka)
1. On application startup, each service instance (`user-service`, `product-service`, `order-service`, `inventory-service`, `api-gateway`) reads its configuration (`spring.application.name`, `server.port`).
2. The service initiates an HTTP POST to `http://localhost:8761/eureka/apps/{APP_NAME}` to register its instance ID, hostname, and port.
3. Every 30 seconds, each service transmits a heartbeat renewal ping to Eureka Server.
4. If Eureka does not receive heartbeats for 90 seconds, the instance is evicted from the discovery registry.

### Workflow H: API Gateway Request Routing & Client-Side Load Balancing
1. An external HTTP request arrives at `http://localhost:8080/api/{service-path}`.
2. Spring Cloud Gateway matches the request path predicate against defined routes (e.g., `/api/products/**` matches `product-service-route`).
3. The Gateway uses Eureka client discovery to resolve `lb://PRODUCT-SERVICE` to the active IP and port.
4. If multiple instances are registered, client-side load balancing selects an instance in round-robin sequence and dispatches the request.

---

## 14. Security Requirements

1. **Stateless JWT-Based Authentication:** No server-side session state (`HttpSession`) is stored. All user identity details are encapsulated within signed tokens.
2. **Cryptographic Signing:** JWT tokens are signed using HMAC-SHA256 (`HS256`) with a strong, externalized secret key.
3. **Password Security:** All user passwords are encrypted using `BCryptPasswordEncoder` with an appropriate work factor (salt rounds = 10 or 12). Plaintext passwords are never persisted.
4. **Token Expiration:** JWT tokens carry an explicit `exp` claim (e.g., 24 hours validity). Expired tokens are rejected immediately with HTTP 401 Unauthorized.
5. **Role-Based Access Control (RBAC):** Endpoints are protected by role checks:
   - Public: `/api/auth/**`, `GET /api/products/**`
   - Customer & Admin: `/api/cart/**`, `/api/orders/**`
   - Admin Only: `POST/PUT/DELETE /api/products/**`, `/api/inventory/replenish`
6. **Response Hygiene:** Passwords, password hashes, and sensitive internal fields are excluded from all DTO response models.
7. **Secret Management:** JWT secret keys and credentials are read from application environment properties and never hardcoded in source control.

---

## 15. Service-to-Service Communication Requirements

1. **Synchronous REST Communication:** Inter-service communication between `Order Service` and `Inventory Service` is executed synchronously over HTTP REST.
2. **Spring Cloud OpenFeign:** The `Order Service` declares typed Feign client interfaces (`InventoryClient`, `ProductClient`) annotated with `@FeignClient`.
3. **Decoupled DTOs:** Request and response schemas transferred between services utilize independent DTO contracts to avoid binary class coupling.
4. **Dynamic Host Resolution:** OpenFeign integrates with Eureka to dynamically resolve service instance locations using service names rather than static IP addresses.

---

## 16. API Gateway Requirements

1. **Single Entry Point:** The API Gateway operates on port `8080` as the sole public-facing interface for all QuickCart Logistics clients.
2. **Path Predicate Routing:** Incoming paths are mapped to downstream services:
   - `/api/users/**`, `/api/auth/**` -> `lb://USER-SERVICE`
   - `/api/products/**`, `/api/categories/**` -> `lb://PRODUCT-SERVICE`
   - `/api/orders/**`, `/api/cart/**` -> `lb://ORDER-SERVICE`
   - `/api/inventory/**` -> `lb://INVENTORY-SERVICE`
3. **Load Balancing via Service Discovery:** Gateway resolves service names using `lb://<SERVICE-ID>` to distribute load evenly across active replicas.
4. **Separation of Concerns (No Business Logic):** The API Gateway is strictly limited to routing, load balancing, and header forwarding; zero business or transactional logic is placed in the Gateway.

---

## 17. Service Discovery Requirements

1. **Centralized Registry:** Netflix Eureka Server runs on port `8761`.
2. **Automatic Self-Registration:** All microservices automatically register on startup via `@EnableDiscoveryClient` and configuration `eureka.client.register-with-eureka: true`.
3. **Dynamic Topology:** New service instances can be spawned on dynamic ports and will become instantly discoverable without gateway reconfigurations.
4. **Heartbeat & Health Eviction:** Periodic heartbeat monitoring ensures failed or terminated instances are promptly purged from the lookup table.

---

## 18. Order and Inventory Consistency Requirements

1. **Pre-Order Stock Verification:** An order must never transition to `CONFIRMED` status without explicit stock verification and validated deduction from `inventory-service`.
2. **Non-Negative Stock Invariant:** Inventory quantities must satisfy `available_quantity >= 0` at all times. If `available_quantity < requested_quantity`, deduction must fail.
3. **Validated Local Transactions (No Distributed Locking):** Stock decrement operations execute within `inventory-service`'s local transaction. The multi-service workflow is coordinated via failure-safe REST calls without distributed two-phase commit.
4. **Failure Abort:** If inventory deduction fails (due to insufficient stock, invalid cart data, or network errors), the order must not be confirmed, inventory must not be incorrectly reduced, and the user's cart is preserved.

---

## 19. Error Handling Requirements

All microservices implement centralized exception handling using `@RestControllerAdvice` to ensure uniform error structures:

```json
{
  "timestamp": "2026-09-19T16:20:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Detailed error explanation",
  "path": "/api/orders/checkout"
}
```

### Specific Error Scenarios & HTTP Status Codes:
- **Invalid Credentials (HTTP 401 Unauthorized):** Incorrect password or non-existent email during login.
- **Duplicate Email (HTTP 409 Conflict):** Attempting to register an email that is already registered in `user-service`.
- **Invalid / Expired JWT (HTTP 401 Unauthorized):** Request to protected route with missing, expired, or tampered token.
- **Unauthorized Role Access (HTTP 403 Forbidden):** `CUSTOMER` role attempting to execute `ADMIN` product modifications.
- **Product Not Found (HTTP 404 Not Found):** Querying or adding a non-existent `productId` to cart.
- **Insufficient Inventory (HTTP 400 Bad Request):** Checkout requested quantity exceeds `available_quantity`.
- **Empty Cart Checkout (HTTP 400 Bad Request):** Attempting to checkout with zero items in cart.
- **Invalid Quantity (HTTP 400 Bad Request):** Adding or updating a cart item with `quantity <= 0`.
- **Validation Errors (HTTP 400 Bad Request):** Missing mandatory fields, negative prices, or malformed email syntax.

---

## 20. Testing Requirements

1. **Unit Testing:**
   - Test individual Service layer classes using JUnit 5 and Mockito.
   - Mock all Repository interfaces and external Feign client dependencies.
2. **Integration Testing:**
   - Test REST Controller endpoints using `@SpringBootTest` and `MockMvc`.
   - Verify JPA queries against in-memory H2 database.
3. **Authentication & Security Testing:**
   - Test login token generation, token expiration verification, and role-based endpoint access control.
4. **Failure Scenario & Boundary Testing:**
   - Test insufficient stock conditions, concurrent cart updates, malformed payloads, and duplicate user registrations.
5. **End-to-End Workflow Testing:**
   - Execute full registration -> login -> add product -> cart addition -> checkout -> inventory deduction flow via API Gateway.

---

## 21. Deployment and Environment Requirements

### 21.1 Port Allocation Table

| Service | Port | Base URL | Database URL |
|---|---|---|---|
| **Eureka Server** | `8761` | `http://localhost:8761` | N/A (Registry Memory) |
| **API Gateway** | `8080` | `http://localhost:8080` | N/A (Routing Engine) |
| **User Service** | `8081` | `http://localhost:8081` | `jdbc:h2:mem:userdb` |
| **Product Service** | `8082` | `http://localhost:8082` | `jdbc:h2:mem:productdb` |
| **Order Service** | `8083` | `http://localhost:8083` | `jdbc:h2:mem:orderdb` |
| **Inventory Service** | `8084` | `http://localhost:8084` | `jdbc:h2:mem:inventorydb` |

### 21.2 Deterministic Startup Dependency Order
To ensure proper discovery registration and dependency resolution, services must be launched in the following sequence:
1. **Step 1:** Launch `Eureka Server` (`eureka-server` :8761). Verify Eureka Dashboard is accessible at `http://localhost:8761`.
2. **Step 2:** Launch Business Services (`user-service` :8081, `product-service` :8082, `inventory-service` :8084).
3. **Step 3:** Launch `order-service` (:8083), allowing its Feign client to resolve `INVENTORY-SERVICE` via Eureka.
4. **Step 4:** Launch `API Gateway` (`api-gateway` :8080) to bind all registered routes.

---

## 22. Requirements Traceability Matrix (RTM)

| Requirement ID | Requirement Name | Service / Component | Planned Test Strategy | Target Review Rubric |
|---|---|---|---|---|
| **FR-01** | User Registration | `user-service` | Unit test (`UserServiceTest`), MockMvc integration test | Rubric 1, Rubric 3 |
| **FR-02** | User Login | `user-service` | Unit test with BCrypt matcher, Integration test | Rubric 1, Rubric 3 |
| **FR-03** | JWT Authentication | `user-service` / `api-gateway` | Unit test (`JwtUtilTest`), Protected route filter test | Rubric 3, Rubric 4 |
| **FR-04** | Product Creation | `product-service` | MockMvc test with Admin authorization | Rubric 1, Rubric 2 |
| **FR-05** | Product Retrieval | `product-service` | Unit test (`ProductServiceTest`), Repository test | Rubric 1, Rubric 2 |
| **FR-06** | Product Update | `product-service` | MockMvc integration test | Rubric 1, Rubric 2 |
| **FR-07** | Product Deletion | `product-service` | MockMvc integration test | Rubric 1, Rubric 2 |
| **FR-08** | Cart Item Addition | `order-service` | Cart service unit test, positive quantity validation | Rubric 1, Rubric 2 |
| **FR-09** | Cart Retrieval | `order-service` | MockMvc test verifying subtotal calculations | Rubric 1, Rubric 2 |
| **FR-10** | Cart Quantity Update | `order-service` | Unit test verifying quantity modification | Rubric 1, Rubric 2 |
| **FR-11** | Cart Item Removal | `order-service` | Unit test verifying item deletion from cart | Rubric 1, Rubric 2 |
| **FR-12** | Order Placement | `order-service` | Feign mock integration test, Order creation test | Rubric 1, Rubric 2 |
| **FR-13** | Order Retrieval | `order-service` | Unit test with user ownership checks | Rubric 1, Rubric 2 |
| **FR-14** | Inventory Availability Check | `inventory-service` | MockMvc integration test | Rubric 1, Rubric 2 |
| **FR-15** | Inventory Stock Deduction | `inventory-service` | Unit test verifying non-negative deduction | Rubric 1, Rubric 2 |
| **FR-16** | Insufficient Inventory Handling | `order-service` / `inventory-service` | Negative scenario test (stock shortage error) | Rubric 1, Rubric 2 |
| **FR-17** | Service Registration | `eureka-server` + All | Eureka Dashboard verification test | Rubric 2 |
| **FR-18** | Service Discovery | `eureka-server` + Clients | Inter-service OpenFeign lookup test | Rubric 2 |
| **FR-19** | API Gateway Request Routing | `api-gateway` | Gateway WebTestClient route verification | Rubric 4 |
| **FR-20** | Load Balancing | `api-gateway` / `order-service` | Gateway multi-instance routing test | Rubric 4 |
| **FR-21** | Standardized Error Handling | All Microservices | `@ControllerAdvice` unit and integration tests | Rubric 1 |
| **FR-22** | Testing and Validation | All Modules | Maven test execution (`mvn test`) across modules | Rubric 1, Rubric 2 |

---

## 23. Review 1 Coverage and Phasing Status

This document and the corresponding Maven project structure address the academic evaluation rubrics for Review 1:

### Rubric 1: Problem Analysis and Requirement Specification
- **Status:** **Fully Satisfied & Documented.**
- **Evidence:** Comprehensive business scenario analysis, architectural problem statement, 22 numbered functional requirements, 11 non-functional requirements, data dictionaries, error specifications, and full requirements traceability matrix in `docs/requirements.md`.

### Rubric 2: Microservice Identification and Service Discovery
- **Status:** **Architecture & Structure Configured (Implementation Staged).**
- **Evidence:** Clean multi-module Maven structure established (`eureka-server`, `api-gateway`, `user-service`, `product-service`, `order-service`, `inventory-service`). Eureka configuration files and main application classes compile cleanly. Inter-service REST contracts via OpenFeign are defined.

### Rubric 3: JWT Authentication
- **Status:** **Specification Completed (Implementation in Next Phase).**
- **Evidence:** Stateless authentication requirements, token claim structure, BCrypt hashing, and role hierarchy (`CUSTOMER`, `ADMIN`) are specified. Security filter implementation and token generation logic will be coded in Phase 3.

### Rubric 4: API Gateway Configuration
- **Status:** **Architecture & Routing Configured (Implementation in Next Phase).**
- **Evidence:** Gateway routing rules, path predicates, and `lb://` service discovery mapping on port `8080` are defined in `api-gateway/src/main/resources/application.yml`. Custom filter logic will be implemented in subsequent phases.

### Rubric 5: LinkedIn Article
- **Status:** **Documented for Future Publishing.**
- **Evidence:** Technical overview, architectural diagrams, and project milestones will be summarized into a professional LinkedIn technical article following practical implementation milestones.
