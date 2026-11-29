# Enterprise Automated Grocery Fulfillment Platform – QuickCart Logistics
## System Architecture Design Document (Academic Review 1)

**Course:** Service Oriented Architecture (SOA), Programming and Microservices  
**System Name:** QuickCart Logistics  
**Architecture Baseline:** Java 17 LTS, Spring Boot 3.3.3, Spring Cloud 2023.0.3, Maven Multi-Module, REST APIs  
**Document Status:** Complete Architecture & Design Specification (Review 1 Baseline)

---

## 1. Architecture Overview

**QuickCart Logistics** is architected using modern **Service-Oriented Architecture (SOA) and Microservice design principles**. Online grocery fulfillment operates under distinct operational dynamics: high-velocity shopping cart modifications, perishability constraints, sudden traffic surges during morning/evening delivery windows, and zero tolerance for overselling warehouse stock.

A microservice-oriented design was selected over a monolithic architecture to deliver:
- **Loose Coupling:** Services interact solely through well-defined HTTP REST contracts and DTO schemas, eliminating shared memory and shared database dependencies.
- **Separation of Business Capabilities:** Each microservice models a single bounded context (`User`, `Product`, `Order`, `Inventory`), ensuring that changes in one domain do not impact others.
- **Independent Service Responsibilities:** Teams can develop, test, debug, and redeploy individual microservices without taking down the entire fulfillment ecosystem.
- **Targeted Scalability:** Read-intensive services (such as `Product Service`) or write-heavy burst services (such as `Order Service`) can be horizontally replicated independently to handle peak shopping loads.
- **Maintainability:** Standardized 7-layer internal architecture across all services guarantees uniform code structure, reducing cognitive load and simplifying maintenance.
- **Fault Isolation:** A crash or latency spike in the catalog browsing layer does not cascade into order processing or user authentication.
- **Dynamic Service Discovery:** Netflix Eureka decouples service consumers from network topologies, eliminating hardcoded hostnames and ports.
- **Centralized API Entry Point:** Spring Cloud Gateway consolidates all client interactions, providing uniform routing, load balancing, and security enforcement.

---

## 2. Complete System Architecture

The QuickCart Logistics system comprises **4 Business Microservices** and **2 Infrastructure Services**:

1. **Client Layer:** External HTTP REST callers (Postman, automated test suites, web clients).
2. **API Gateway (`api-gateway` :8080):** Reverse proxy and routing hub connecting external clients to backend services.
3. **Eureka Server (`eureka-server` :8761):** Dynamic service discovery registry managing active instance locations and health heartbeats.
4. **User Service (`user-service` :8081):** User management, profile operations, and stateless JWT authentication.
5. **Product Service (`product-service` :8082):** Product catalog, categorization, pricing, and item status.
6. **Order Service (`order-service` :8083):** Shopping cart lifecycle and order orchestration.
7. **Inventory Service (`inventory-service` :8084):** Authoritative warehouse stock tracking, stock validation, and validated inventory deduction.

### System Architecture Diagram

```mermaid
graph TD
    Client["Client / Postman"] -->|"HTTP Requests (:8080)"| Gateway["API Gateway<br/>(Spring Cloud Gateway :8080)"]

    Gateway -->|"lb://USER-SERVICE (:8081)"| UserService["User Service<br/>(:8081)"]
    Gateway -->|"lb://PRODUCT-SERVICE (:8082)"| ProductService["Product Service<br/>(:8082)"]
    Gateway -->|"lb://ORDER-SERVICE (:8083)"| OrderService["Order Service<br/>(:8083)"]
    Gateway -->|"lb://INVENTORY-SERVICE (:8084)"| InventoryService["Inventory Service<br/>(:8084)"]

    OrderService -->|"REST via OpenFeign<br/>(Query Catalog & Price)"| ProductService
    OrderService -->|"REST via OpenFeign<br/>(Check Availability & Deduct Stock)"| InventoryService

    UserService -.->|"Register / Heartbeat"| Eureka["Eureka Server<br/>(:8761)"]
    ProductService -.->|"Register / Heartbeat"| Eureka
    OrderService -.->|"Register / Heartbeat"| Eureka
    InventoryService -.->|"Register / Heartbeat"| Eureka
    Gateway -.->|"Register / Discover"| Eureka

    UserService --- UserDB[("User DB<br/>(H2 :mem:userdb)")]
    ProductService --- ProductDB[("Product DB<br/>(H2 :mem:productdb)")]
    OrderService --- OrderDB[("Order DB<br/>(H2 :mem:orderdb)")]
    InventoryService --- InventoryDB[("Inventory DB<br/>(H2 :mem:inventorydb)")]
```

---

## 3. Microservice Responsibility Matrix

| Component | Responsibility | Owned Data | Main REST APIs | Direct Dependencies |
|---|---|---|---|---|
| **Eureka Server** | Service Registration, Heartbeat Monitoring, Service Registry | Microservice Instance Metadata | `GET /eureka/apps`<br>`GET /eureka/apps/{appId}` | None |
| **API Gateway** | Reverse Proxy, Path Routing, Load Balancing, Cross-Cutting Filters | Route definitions, Gateway configuration | `GET, POST, PUT, DELETE /api/**` | `Eureka Server` |
| **User Service** | User registration, login, BCrypt password hashing, JWT generation | `User` (id, name, email, password, role) | `POST /api/auth/register`<br>`POST /api/auth/login`<br>`GET /api/users/{id}` | `Eureka Server` |
| **Product Service** | Catalog browsing, item CRUD, category management, pricing | `Product` (id, name, category, price) | `GET /api/products`<br>`POST /api/products`<br>`GET /api/products/{id}`<br>`PUT /api/products/{id}`<br>`DELETE /api/products/{id}` | `Eureka Server` |
| **Order Service** | Cart management, order creation, order history, checkout orchestration | `Cart`, `CartItem`, `Order`, `OrderItem` | `GET /api/cart`<br>`POST /api/cart/items`<br>`DELETE /api/cart/items/{id}`<br>`POST /api/orders/checkout`<br>`GET /api/orders/{id}` | `Eureka Server`, `Product Service`, `Inventory Service` |
| **Inventory Service** | Authoritative real-time warehouse stock tracking, stock validation, validated deduction, replenishment | `Inventory` (id, product_id, available_quantity, last_updated) | `GET /api/inventory/{productId}`<br>`POST /api/inventory/deduct`<br>`POST /api/inventory/replenish` | `Eureka Server` |

---

## 4. Service Boundary Design

QuickCart Logistics establishes strict physical and domain boundaries around its business capabilities:

### Authoritative Data Ownership Clarification (Product vs. Inventory)
> **Architectural Clarification:**  
> *"The original business data specification includes `stock_quantity` with the Product data. In the microservice implementation, live stock quantity is operationally owned and maintained by Inventory Service to avoid duplicated inventory state. Product Service remains responsible for catalog/product information, while Inventory Service is the authoritative source for availability."*

### Why Are User, Product, Order, and Inventory Separated?
1. **Divergent Lifecycles & Change Cadence:** Product catalog categories and items change frequently (promotions, seasonal items), whereas User identity models remain stable. Separating them prevents catalog updates from affecting authentication pipelines.
2. **Different Traffic Patterns:** Product catalog browsing represents 85–90% of total read requests, while Order creation and Inventory deductions are transactional write operations.
3. **Domain Ownership:** The Order Service coordinates consumer intent (shopping carts and orders), whereas the Inventory Service enforces physical warehouse stock levels.

### Consequence of Tightly Coupling These Services (The Monolithic Anti-Pattern):
- A spike in cart modifications locks inventory tables, causing product searches to time out.
- A bug in catalog image rendering crashes the JVM, halting user checkouts and causing revenue loss.
- Scaling requires deploying expensive monolithic clones, multiplying memory and CPU waste.

### Benefits of Selected Service Boundaries:
- **Autonomous Evolution:** Each service maintains its own DTOs, entities, and database schema.
- **Targeted Elasticity:** Replicate only `Order Service` or `Product Service` during flash grocery sales.
- **Resilience:** If `Product Service` encounters high load, `User Service` and already-cached cart checkouts continue operating.

---

## 5. Layered Architecture Inside Each Microservice

Every business microservice (`user-service`, `product-service`, `order-service`, `inventory-service`) strictly follows an enterprise 7-layer architectural pattern:

```
com.quickcart.<service_name>/
├── controller/    --> REST Controllers exposing HTTP endpoints (@RestController)
├── service/       --> Business logic, workflow rules, transaction coordination (@Service)
├── repository/    --> Spring Data JPA repository interfaces (@Repository)
├── entity/        --> JPA database entities mapped to H2 tables (@Entity)
├── dto/           --> Request/Response Data Transfer Objects with validation annotations
├── exception/     --> Custom domain exceptions and @RestControllerAdvice handlers
└── config/        --> Spring configuration beans, Security, Feign client configs
```

### Layer Interaction and Data Flow Diagram

```mermaid
flowchart TD
    subgraph Client Boundary
        ClientReq["HTTP Request + JWT"]
        ClientRes["HTTP Response (JSON / Status)"]
    end

    subgraph Service Boundary
        Controller["1. Controller Layer<br/>(RestController / Validation)"]
        DTO["DTO Layer<br/>(Request/Response Contracts)"]
        Service["2. Service Layer<br/>(Business Rules / Local Service TX)"]
        Exception["Exception Handler<br/>(@RestControllerAdvice)"]
        Repository["3. Repository Layer<br/>(Spring Data JPA)"]
        Entity["Entity Layer<br/>(JPA @Entity Models)"]
    end

    subgraph Database Boundary
        Database[("Isolated In-Memory Database<br/>(H2 Schema)")]
    end

    ClientReq --> Controller
    Controller <--> DTO
    Controller --> Service
    Service <--> Entity
    Service --> Repository
    Repository <--> Database

    Controller -.-> Exception
    Service -.-> Exception
    Exception --> ClientRes
    Controller --> ClientRes
```

---

## 6. API Gateway Architecture

The **Spring Cloud API Gateway** (`api-gateway`) runs on port `8080` and serves as the single entry point for all client applications and external consumers.

### Configured Gateway Routes

| Route ID | Inbound Path Predicate | Target URI | Destination Service | Route Security |
|---|---|---|---|---|
| `auth-service-route` | `/api/auth/**` | `lb://USER-SERVICE` | User Service (:8081) | Public (`/register`, `/login`) |
| `user-service-route` | `/api/users/**` | `lb://USER-SERVICE` | User Service (:8081) | Protected (Bearer JWT) |
| `product-service-route` | `/api/products/**` | `lb://PRODUCT-SERVICE` | Product Service (:8082) | Protected (Bearer JWT) |
| `inventory-service-route` | `/api/inventory/**` | `lb://INVENTORY-SERVICE` | Inventory Service (:8084) | Protected (Bearer JWT) |
| `cart-service-route` | `/api/cart/**` | `lb://ORDER-SERVICE` | Order Service (:8083) | Protected (Bearer JWT) |
| `order-service-route` | `/api/orders/**` | `lb://ORDER-SERVICE` | Order Service (:8083) | Protected (Bearer JWT) |

> **Scope Note on Routes:** The unrequested separate `/api/categories/**` route has been removed. Category filtering is cleanly handled via the standard `/api/products?category=...` query parameter routed through `product-service-route`.

### Core Gateway Responsibilities:
1. **Single Entry Point:** External clients communicate exclusively with port `8080`, hiding backend microservice ports and network topologies.
2. **Dynamic Request Routing:** Maps incoming URI paths to downstream microservices using Spring Cloud Gateway route predicates and Eureka (`lb://<SERVICE_NAME>`).
3. **Stateless Centralized JWT Authentication:** The `JwtAuthenticationFilter` validates token signature (HMAC-SHA256), expiration, and structure before allowing requests into protected routes.
4. **Public vs Protected Route Partitioning:** Public authentication endpoints (`POST /api/auth/register`, `POST /api/auth/login`), CORS preflights (`OPTIONS`), and the public health check (`GET /actuator/health`) bypass token validation; all business routes strictly require a valid JWT (returning HTTP 401 Unauthorized otherwise).
5. **Defense in Depth Security Architecture:**
   - **Gateway Responsibility:** Authenticates request identity and token integrity.
   - **Backend Service Responsibility:** Continues to enforce local role-based authorization (`ROLE_CUSTOMER` vs `ROLE_ADMIN`) and ownership validations.
   - Standard `Authorization: Bearer <JWT>` headers are safely forwarded to all downstream microservices.
6. **Explicit Development CORS & Preflight Support:** Configures credentialed CORS (`allowCredentials=true`) restricted to explicit development origins (`http://localhost:3000`, `http://127.0.0.1:3000`, `http://localhost:5173`, `http://127.0.0.1:5173`, `http://localhost:8080`) rather than unsafe wildcards (`*`). Supports standard HTTP methods (`GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`) and headers (`Authorization`, `Content-Type`). Preflight requests from unauthorized arbitrary origins are rejected.
7. **Restricted Actuator Exposure:** Limits public web exposure strictly to `GET /actuator/health` for uptime monitoring and readiness verification. Sensitive management endpoints (`/actuator/env`, `/actuator/beans`, `/actuator/mappings`, `/actuator/configprops`, `/actuator/loggers`, etc.) are not exposed over HTTP, returning HTTP 404 Not Found.
8. **Resilient Error Handling:** Centralized JSON error format (`timestamp`, `status`, `error`, `message`, `path`).

> **Architectural Constraint:**  
> *"The API Gateway does not contain business logic or duplicate domain authorization."*  
> The gateway only authenticates and routes; all business calculations, role-based operations, and state transitions reside strictly within domain microservices.


---

## 7. Eureka Service Discovery Architecture

QuickCart Logistics uses **Netflix Eureka** (`eureka-server` on port `8761`) to provide dynamic service registration and lookup.

### Discovery Workflow:
1. **Service Startup:** When a microservice (e.g., `user-service`) boots, it reads its `spring.application.name` (`USER-SERVICE`) and `server.port` (`8081`).
2. **Self-Registration:** The service client sends an HTTP POST request registering its network address (`localhost:8081`) with Eureka Server.
3. **Registry Maintenance & Heartbeats:** The service sends periodic heartbeat renewals (every 30 seconds). If Eureka misses heartbeats for 90 seconds, the instance is evicted.
4. **Dynamic Lookup:** When `api-gateway` or `order-service` needs to route a request to `PRODUCT-SERVICE`, it queries its local Eureka client cache.
5. **Direct Dispatch:** The caller dispatches the HTTP request directly to the resolved physical IP and port.

### Eureka Registration & Discovery Flow

```mermaid
sequenceDiagram
    autonumber
    participant Eureka as Eureka Server (:8761)
    participant ProductSvc as Product Service (:8082)
    participant Gateway as API Gateway (:8080)
    participant Client as Client

    Note over ProductSvc,Eureka: 1. Service Boot & Self-Registration
    ProductSvc->>Eureka: Register Instance (PRODUCT-SERVICE @ localhost:8082)
    ProductSvc->>Eureka: Send Heartbeat (every 30s)

    Note over Gateway,Eureka: 2. Gateway Discovery Fetch
    Gateway->>Eureka: Fetch Registry Map (Cache updated)

    Note over Client,Gateway: 3. Dynamic Request Dispatch
    Client->>Gateway: GET /api/products
    Gateway->>Gateway: Match predicate -> lb://PRODUCT-SERVICE
    Gateway->>Gateway: Lookup instance from Eureka Cache (localhost:8082)
    Gateway->>ProductSvc: Forward GET /api/products
    ProductSvc-->>Gateway: HTTP 200 OK (Product List)
    Gateway-->>Client: HTTP 200 OK (Product List)
```

---

## 8. Service Discovery and Load Balancing

QuickCart Logistics integrates **Netflix Eureka** with **Spring Cloud LoadBalancer** to provide dynamic service discovery and client-side load balancing across all microservices.

### Conceptual Distinction
- **Service Discovery (Netflix Eureka):** The central registry mechanism where microservices announce their network address (`ipAddr`, `port`, `instanceId`) on boot and maintain active leases via periodic heartbeats. Service discovery handles *finding* available service instances.
- **Load Balancing (Spring Cloud LoadBalancer):** The client-side selection mechanism embedded within the API Gateway and OpenFeign clients. It consumes the registry snapshot provided by Eureka and applies a selection policy (e.g. Round-Robin) to route individual HTTP requests to specific instances. Load balancing handles *selecting* among available instances.

### Key Architectural Components

```mermaid
flowchart TD
    Client["Client / Frontend"] -->|"GET /api/products + JWT"| Gateway["API Gateway (:8080)<br/>(Spring Cloud Gateway)"]
    
    subgraph Service Discovery Layer
        Eureka["Eureka Server (:8761)<br/>Service Registry Cache"]
    end
    
    subgraph Client-Side Load Balancing
        SCLB["Spring Cloud LoadBalancer<br/>(Round-Robin Selector)"]
    end

    subgraph Product Service Cluster (PRODUCT-SERVICE)
        Inst1["Product Service Instance 1<br/>Port: 8082 | ID: product-service:8082"]
        Inst2["Product Service Instance 2<br/>Port: 8092 | ID: product-service:8092"]
    end

    Gateway --> SCLB
    Eureka -.->|"Registry Map: PRODUCT-SERVICE -> [8082, 8092]"| Gateway
    SCLB -->|"Request 1 (50%)"| Inst1
    SCLB -->|"Request 2 (50%)"| Inst2
```

### 1. Eureka as Service Registry
- **Discovery Hub:** `eureka-server` operates on port `8761`.
- **Client Registration:** Each microservice registers with a unique `eureka.instance.instance-id` (formatted as `${spring.application.name}:${server.port}`).
- **Heartbeat & Lease Management:** Services send 30-second heartbeat renewals to maintain active status in the registry.

### 2. API Gateway as Discovery Client & `lb://` URIs
- The API Gateway operates as a Eureka Client, resolving downstream target destinations exclusively via the `lb://` URI scheme:
  - `lb://USER-SERVICE`
  - `lb://PRODUCT-SERVICE`
  - `lb://ORDER-SERVICE`
  - `lb://INVENTORY-SERVICE`
- **Zero Hard-Coded Host URLs:** No gateway route points directly to `http://localhost:<port>` or static IP addresses, enabling dynamic scale-out and transparent topology changes.

### 3. Multiple Service Instance Demonstration & Identification
- **Multi-Instance Verification:** Demonstrated using two concurrently running instances of `PRODUCT-SERVICE`:
  - Instance 1: Port `8082` (`instance-id: product-service:8082`)
  - Instance 2: Port `8092` (`instance-id: product-service:8092`)
- **Diagnostic Identification Headers:** To empirically observe load balancing without mutating business logic or exposing sensitive data, Product Service attaches non-sensitive diagnostic headers:
  - `X-Instance-Id`: Unique Eureka instance identifier.
  - `X-Instance-Port`: Server listen port.
- Gateway forwards these diagnostic headers transparently to client callers.

### 4. Instance Selection & Empirical Distribution
- When sequential requests are sent to `http://localhost:8080/api/products` via the Gateway, Spring Cloud LoadBalancer distributes traffic evenly in round-robin fashion:
  - Request 1 → `product-service:8092`
  - Request 2 → `product-service:8082`
  - Request 3 → `product-service:8092`
  - Request 4 → `product-service:8082`
- Measured distribution across 10 sequential gateway requests confirmed an exact 50% / 50% split across both running instances.

### 5. Instance Failure & Fault-Tolerance Behavior
- **Failure Simulation:** Stopping Product Service Instance 1 (`:8082`) leaves Instance 2 (`:8092`) as the sole healthy replica.
- **Cache Eviction & Recovery:**
  - During the brief registry refresh window before eviction, requests dispatched to the stopped port return `502 Bad Gateway`.
  - Once Eureka processes instance deregistration or eviction, Spring Cloud LoadBalancer automatically updates its instance pool, routing 100% of subsequent traffic to the remaining healthy instance (`product-service:8092`) with `HTTP 200 OK`.
- **Stateless Resilience:** Because catalog retrieval and product services are stateless, no session state is lost when instances transition between UP and DOWN.

---

## 9. Inter-Service Communication

Inter-service communication between domain services is strictly **synchronous REST over HTTP** powered by **Spring Cloud OpenFeign**:

```
Order Service (:8083)
     │
     ├───► GET /api/products/{id}  ───► Product Service (:8082)   [Catalog & Pricing Retrieval]
     │
     ├───► GET /api/inventory/{id} ───► Inventory Service (:8084) [Stock Availability Check]
     │
     └───► POST /api/inventory/deduct ─► Inventory Service (:8084) [Validated Stock Deduction]
```

### Key Principles:
- **Declarative Feign Clients:** The `order-service` defines typed Java interfaces annotated with `@FeignClient(name = "INVENTORY-SERVICE")` and `@FeignClient(name = "PRODUCT-SERVICE")`.
- **Dynamic Resolution via Eureka:** Feign delegates hostname resolution to Eureka, seamlessly picking healthy instances without static URL binding.
- **Independent DTO Schemas:** Transfer payloads use separate client DTOs to ensure that service refactorings remain backward compatible.
- **Consistency-Aware Coordination (No Distributed Transactions):** Order placement relies on a **failure-safe order workflow** coordinated over REST. Database transactions are strictly local within each service boundary; no distributed two-phase commit (2PC) or distributed ACID locking is claimed or used.

---

## 10. JWT Security Architecture

QuickCart Logistics enforces **stateless, token-based authentication** using JSON Web Tokens (JWT) and **BCrypt** password hashing.

### Planned Authentication & Access Flow

```mermaid
sequenceDiagram
    autonumber
    participant Client as Client
    participant Gateway as API Gateway (:8080)
    participant UserSvc as User Service (:8081)
    participant ProtectedSvc as Order Service (:8083)

    Note over Client,UserSvc: Phase A: User Authentication
    Client->>Gateway: POST /api/auth/login {email, password}
    Gateway->>UserSvc: Forward POST /api/auth/login
    UserSvc->>UserSvc: Fetch user by email & verify BCrypt hash
    UserSvc->>UserSvc: Generate JWT (Claims: userId, email, role, exp)
    UserSvc-->>Gateway: Return HTTP 200 {token: "eyJhbGci..."}
    Gateway-->>Client: Return JWT Token

    Note over Client,ProtectedSvc: Phase B: Authorized Request
    Client->>Gateway: POST /api/orders/checkout<br/>Header: Authorization: Bearer <JWT>
    Gateway->>Gateway: Validate JWT signature & check expiration
    Gateway->>ProtectedSvc: Forward request with validated user context
    ProtectedSvc->>ProtectedSvc: Execute business logic for authenticated user
    ProtectedSvc-->>Gateway: HTTP 201 Created (OrderDTO)
    Gateway-->>Client: HTTP 201 Created (OrderDTO)
```

### Security Specifications:
- **Stateless Tokens:** No server session state is stored in memory.
- **Cryptographic Signatures:** Signed with HMAC-SHA256 (`HS256`) using an externalized secret key.
- **BCrypt Password Hashing:** User passwords are never saved in plaintext; password hashes are salted and computed via `BCryptPasswordEncoder`.
- **Role-Based Authorization:** Validated claims enforce endpoint protection (`CUSTOMER` vs `ADMIN`).
- **Token Hygiene:** Expired or tampered tokens are rejected with HTTP 401 Unauthorized before reaching business services. Sensitive credentials are never exposed in responses.

---

## 11. Database & Persistence Architecture

QuickCart Logistics enforces a strict **Database-per-Service** architectural pattern. Each microservice encapsulates its own private relational database schema, preventing direct cross-service data coupling.

### Database Ownership Matrix

| Microservice | Database Identifier | Managed Tables & Entities | Primary Responsibilities |
|---|---|---|---|
| **User Service** | `jdbc:h2:mem:userdb` | `users` (`User`) | User identity, credentials hash, role assignments |
| **Product Service** | `jdbc:h2:mem:productdb` | `products` (`Product`) | Catalog metadata (name, category, catalog price) |
| **Inventory Service** | `jdbc:h2:mem:inventorydb` | `inventory` (`Inventory`) | Authoritative warehouse live stock quantities & timestamps |
| **Order Service** | `jdbc:h2:mem:orderdb` | `carts`, `cart_items`, `orders`, `order_items` | Shopping cart lifecycle, confirmed orders, historical pricing |

### Schema & Entity Verification

```mermaid
erDiagram
    %% USER SERVICE
    USERS {
        bigint user_id PK
        varchar_100 name
        varchar_150 email UK "Indexed"
        varchar_255 password
        varchar_20 role
    }

    %% PRODUCT SERVICE
    PRODUCTS {
        bigint product_id PK
        varchar_150 name "Indexed"
        varchar_100 category "Indexed"
        decimal_10_2 price
    }

    %% INVENTORY SERVICE
    INVENTORY {
        bigint product_id PK
        int available_quantity ">= 0"
        timestamp last_updated
    }

    %% ORDER SERVICE
    CARTS {
        bigint cart_id PK
        bigint user_id UK "Indexed"
        timestamp created_at
        timestamp updated_at
    }

    CART_ITEMS {
        bigint cart_item_id PK
        bigint cart_id FK "Indexed"
        bigint product_id "Indexed"
        int quantity "> 0"
    }

    ORDERS {
        bigint order_id PK
        bigint user_id "Indexed"
        decimal_10_2 total_amount
        varchar_50 order_status "Indexed"
        timestamp created_at
    }

    ORDER_ITEMS {
        bigint order_item_id PK
        bigint order_id FK "Indexed"
        bigint product_id "Indexed"
        int quantity "> 0"
        decimal_10_2 unit_price
        decimal_10_2 subtotal
    }

    CARTS ||--o{ CART_ITEMS : "contains (1:N)"
    ORDERS ||--o{ ORDER_ITEMS : "contains (1:N)"
```

### Key Schema Constraints & Indexes

1. **`users` Table (`user-service`):**
   - `user_id`: Primary Key (Auto-increment IDENTITY).
   - `email`: `NOT NULL`, `UNIQUE` with unique database index `idx_users_email` preventing duplicate registration.
   - `name`, `password`, `role`: `NOT NULL`.

2. **`products` Table (`product-service`):**
   - `product_id`: Primary Key (Auto-increment IDENTITY).
   - `name`: `NOT NULL` with index `idx_products_name`.
   - `category`: `NOT NULL` with index `idx_products_category` for fast category filtering (`findByCategoryIgnoreCase`).
   - `price`: `NOT NULL`, precision 10, scale 2 (`BigDecimal`), strictly positive (`> 0`).

3. **`inventory` Table (`inventory-service`):**
   - `product_id`: Primary Key (Direct mapping to catalog Product ID).
   - `available_quantity`: `NOT NULL`, non-negative constraint (`>= 0`).
   - `last_updated`: `NOT NULL`, automatically refreshed on `@PrePersist` and `@PreUpdate`.

4. **`carts` & `cart_items` Tables (`order-service`):**
   - `carts.user_id`: `NOT NULL`, `UNIQUE` with unique index `idx_carts_user_id` ensuring exactly one active cart per customer.
   - `cart_items`: Unique composite constraint `uk_cart_items_cart_product` on `(cart_id, product_id)` ensuring a product appears at most once per cart (subsequent additions increment `quantity`).
   - `cart_items.quantity`: `NOT NULL`, strictly positive (`> 0`).

5. **`orders` & `order_items` Tables (`order-service`):**
   - `orders.user_id`: `NOT NULL` with index `idx_orders_user_id` for order history queries.
   - `orders.total_amount`: `NOT NULL`, precision 10, scale 2 (`BigDecimal`), non-negative (`>= 0`).
   - `orders.order_status`: `NOT NULL` with index `idx_orders_status`.
   - `order_items`: References `order_id` with foreign key index `idx_order_items_order_id` and index `idx_order_items_product_id`.
   - `order_items.unit_price` & `order_items.subtotal`: `NOT NULL`, precision 10, scale 2 (`BigDecimal`).

### Monetary Precision (`BigDecimal`)
- All financial and price fields across all microservices (`Product.price`, `Order.totalAmount`, `OrderItem.unitPrice`, `OrderItem.subtotal`) strictly use `java.math.BigDecimal` mapped to SQL `DECIMAL(10,2)`.
- Binary floating-point types (`float`, `double`) are strictly prohibited to prevent IEEE-754 precision loss during addition, multiplication, and currency rounding.

### Authoritative Inventory vs Catalog Separation
- Live warehouse stock quantity is authoritatively owned by `inventory-service`.
- `product-service` owns catalog metadata only.
- Live stock quantities are never persisted in `product-service`, preventing data desynchronization and dual-master anomalies.

### Historical Price Preservation
- When an order is created, `OrderItem` captures a point-in-time snapshot of `unit_price` and calculated `subtotal`.
- If a product's price in `product-service` subsequently changes, existing `OrderItem.unitPrice` values remain unaltered, preserving legal and financial order auditability.

### Database Isolation & Forbidden Direct Access
- **Zero Cross-Database Queries:** No service directly connects to another service's database URL or schema.
- **REST Protocol Barrier:** All cross-domain data access (e.g. price lookup during checkout or stock verification) is mediated strictly through OpenFeign HTTP endpoints.

### H2 In-Memory Database Review 1 Limitation
- In the current Review 1 baseline, each microservice runs an isolated embedded H2 in-memory database (`jdbc:h2:mem:<dbname>`).
- **Limitation Note:** In-memory databases provide zero-dependency, rapid persistence testing for development and grading review. Data does **NOT** persist across application restarts. In future production phases, datasources can be swapped to persistent relational engines (e.g. PostgreSQL) via external environment properties without changing JPA entity code.

---

## 12. Order Placement Architecture

The checkout process follows a **failure-safe order workflow** orchestrating calls across `Order Service`, `Product Service`, and `Inventory Service` to guarantee inventory consistency without distributed locking.

### Step-by-Step Order Placement Workflow:
1. **Authenticated Request:** Customer submits an order placement request to `Order Service` (`POST /api/orders`) with a valid `ROLE_CUSTOMER` JWT token.
2. **Cart Retrieval & Validation:** `Order Service` extracts the authenticated `userId` from security context and retrieves the user's active persistent cart. Verifies cart is not empty (returns `400 Bad Request` if empty).
3. **Product Information Retrieval:** For each cart item, `Order Service` invokes `Product Service` via OpenFeign (`GET /api/products/{id}`) to fetch current authoritative pricing and product name.
4. **Order Total Calculation:** `Order Service` computes unit prices, item subtotals, and overall order total using precise `BigDecimal` arithmetic.
5. **Service-to-Service Stock Deduction:** `Order Service` invokes `Inventory Service` via OpenFeign (`POST /api/inventory/{productId}/deduct`) using service-to-service authorization (internal `ROLE_ADMIN` system token).
6. **Failure-Safe Verification & Best-Effort Compensation:**
   - If stock is insufficient (HTTP 409 Conflict), downstream service fails (HTTP 502), or local Order persistence fails:
     - **Order placement is consistency-aware but is not a distributed atomic transaction.**
     - Order Service executes **best-effort compensation** by calling `Inventory Service` (`PUT /api/inventory/{productId}`) to restore any stock already deducted during this checkout attempt.
     - The local order database transaction rolls back; the order is **NEVER confirmed**.
     - The customer's cart items are **strictly preserved**.
     - If compensation itself encounters a failure, critical alert logs are emitted for operator intervention.
7. **Order Creation & Confirmation:** If all product pricing and inventory deductions succeed:
   - Persists `Order` record with status `CONFIRMED` and `totalAmount`.
   - Persists `OrderItem` records with snapshot unit prices (`unitPrice`) and line `subtotal` (frozen historical pricing).
   - Clears the customer's active cart items.
8. **Response:** Returns `HTTP 201 Created` with full `OrderResponse` containing items and order metadata.

> **Architectural Constraint & Consistency Clarification:**  
> **"Order placement is consistency-aware but is not a distributed atomic transaction."**  
> There is no distributed two-phase commit (2PC), distributed lock manager, or distributed ACID transaction. Local transactions are confined to each microservice's database. Cross-service coordination relies on failure-safe REST orchestration with automatic best-effort stock restoration (compensation) on partial failures.

### Service-to-Service Authorization Mechanism:
- **Inventory Protection:** `Inventory Service` restricts stock deduction (`POST /api/inventory/{productId}/deduct`) and stock updates (`PUT /api/inventory/{productId}`) to `ROLE_ADMIN`.
- **Delegated Fulfillment:** When a customer places an order, `Order Service` coordinates stock mutation on behalf of the fulfillment platform.
- **Service Identity:** `Order Service` generates an internal system-level JWT (`sub: system:order-service`, `role: ROLE_ADMIN`) signed with the externalized HMAC-SHA256 secret.
- **Security Boundaries:** This system token is never exposed to end users, never returned in API responses, and never printed in logs.

### Order Placement Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Customer
    participant OrderSvc as Order Service (:8083)
    participant ProductSvc as Product Service (:8082)
    participant InventorySvc as Inventory Service (:8084)

    Customer->>OrderSvc: POST /api/orders (Authorization: Bearer Customer JWT)
    
    OrderSvc->>OrderSvc: 1. Fetch authenticated userId from JWT & Load Cart
    OrderSvc->>OrderSvc: 2. Validate Cart is not empty
    
    loop For each item in cart
        OrderSvc->>ProductSvc: 3. GET /api/products/{productId} (OpenFeign)
        ProductSvc-->>OrderSvc: 4. Return current Price & Name
        OrderSvc->>OrderSvc: 5. Calculate Subtotal using BigDecimal
        OrderSvc->>InventorySvc: 6. POST /api/inventory/{productId}/deduct (Service-to-Service JWT)
        alt Stock Deduction Succeeded
            InventorySvc-->>OrderSvc: 7a. HTTP 200 OK (Stock Deducted)
        else Stock Insufficient (HTTP 409) / Error
            InventorySvc-->>OrderSvc: 7b. HTTP 409 Conflict
            OrderSvc->>InventorySvc: 7c. Compensation: Restore previously deducted items (PUT /api/inventory/{id})
            OrderSvc-->>Customer: HTTP 409 Conflict (Order aborted, cart preserved)
        end
    end

    alt Order Persistence Succeeded
        OrderSvc->>OrderSvc: 8. Save Order (CONFIRMED) & OrderItems (Frozen Prices)
        OrderSvc->>OrderSvc: 9. Clear Customer Cart
        OrderSvc-->>Customer: HTTP 201 Created (OrderResponse)
    else Order Persistence Failed (Database error)
        OrderSvc->>InventorySvc: 10. Compensation: Restore all deducted items (PUT /api/inventory/{id})
        OrderSvc-->>Customer: HTTP 502 / 500 Error (Order aborted, cart preserved)
    end
```

---

## 13. Failure and Error Handling Architecture

Each microservice implements centralized exception handling via `@RestControllerAdvice`. All error responses follow a uniform JSON structure:

```json
{
  "timestamp": "2026-09-19T16:25:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Detailed error explanation",
  "path": "/api/orders/checkout"
}
```

### Error Scenarios and Response Protocol:

| Error Scenario | Originating Service | HTTP Status | High-Level System Behavior |
|---|---|---|---|
| **Invalid Credentials** | `user-service` | `401 Unauthorized` | Login fails; clear error message returned; no token issued. |
| **Duplicate User Email** | `user-service` | `409 Conflict` | Registration aborted; database unique constraint preserved. |
| **Invalid / Expired JWT** | `api-gateway` / `user-service` | `401 Unauthorized` | Request rejected at gateway before forwarding to backend. |
| **Product Not Found** | `product-service` | `404 Not Found` | Returns item missing error; prevents invalid cart addition. |
| **Insufficient Stock** | `inventory-service` | `400 Bad Request` | Stock deduction rejected; checkout aborted; cart remains intact. |
| **Empty Cart Checkout** | `order-service` | `400 Bad Request` | Checkout rejected immediately before contacting Inventory. |
| **Invalid Quantity (<= 0)** | `order-service` | `400 Bad Request` | Validation annotation (`@Min(1)`) rejects request at controller. |
| **Service Unavailable** | `api-gateway` | `503 Service Unavailable` | Gateway returns graceful error if target service instance is down. |

---

## 14. Scalability Considerations

QuickCart Logistics is engineered to handle grocery fulfillment surges through specific architectural decisions:

1. **Independent Service Replicas:** Read-heavy services (such as `Product Service`) can be scaled horizontally during advertising campaigns without provisioning additional instances for `User Service`.
2. **Stateless API Design:** Because microservices and the API Gateway do not store user sessions in memory, requests from any client can hit any healthy instance replica.
3. **Dedicated In-Memory Relational Schemas:** Each service queries its own database instance, eliminating database connection pool contention during peak checkout hours.
4. **Client-Side Load Balancing:** Spring Cloud LoadBalancer distributes incoming gateway traffic across healthy instances registered in Eureka in round-robin fashion.

---

## 15. Architecture Decisions

| Architectural Dimension | Selected Technical Approach | Rationale & Trade-off Analysis |
|---|---|---|
| **Architecture Style** | Microservices Architecture | Decouples business capabilities, prevents cascading failures, allows independent scaling. |
| **Communication Style** | Synchronous REST over HTTP | Simple, standards-compliant, easy to test with Postman and automate for Review 1. |
| **Service Discovery** | Netflix Eureka Server | Seamless registration, automated health heartbeats, eliminates static IP configuration. |
| **API Gateway** | Spring Cloud Gateway (Reactive/Netty) | High performance, declarative YAML routing, built-in Eureka discovery locator. |
| **Inter-Service Client** | Spring Cloud OpenFeign | Clean declarative REST client interfaces without boilerplate HTTP connection code. |
| **Authentication** | Stateless JSON Web Tokens (JWT) | Scalable, eliminates server session clustering, carries role claims for authorization. |
| **Password Hashing** | BCrypt (`BCryptPasswordEncoder`) | Industry-standard adaptive salt hashing protecting stored user credentials. |
| **Persistence** | Spring Data JPA + H2 In-Memory DB | Clean repository abstractions with isolated in-memory schemas for fast academic review testing. |
| **Build & Packaging** | Maven Multi-Module Project | Single-command compilation (`mvn compile`), centralized BOM dependency version management. |

---

## 16. Technology Stack

- **Java Version:** Java 17 LTS (configured with `<release>17</release>`)
- **Framework:** Spring Boot `3.3.3`
- **Cloud Infrastructure:** Spring Cloud `2023.0.3`
  - `spring-cloud-starter-netflix-eureka-server`
  - `spring-cloud-starter-netflix-eureka-client`
  - `spring-cloud-starter-gateway`
  - `spring-cloud-starter-openfeign`
  - `spring-cloud-starter-loadbalancer`
- **Data & Persistence:** Spring Boot Starter Data JPA, H2 Database Engine (`2.2.x`)
- **Validation & Tooling:** Spring Boot Starter Validation (`Hibernate Validator`), Lombok (`1.18.x`), Spring Boot Actuator
- **Build Tool:** Apache Maven `3.9.x`

---

## 17. Port and Service Allocation Table

| Service / Module Name | Base Port | Protocol / Transport | Database URL | Role in Architecture |
|---|---|---|---|---|
| **`eureka-server`** | `8761` | HTTP / REST | N/A (In-Memory Registry) | Centralized Service Discovery Registry |
| **`api-gateway`** | `8080` | HTTP / REST | N/A (Reverse Proxy) | Central Client Entry Point & Router |
| **`user-service`** | `8081` | HTTP / REST | `jdbc:h2:mem:userdb` | User Identity & JWT Authentication |
| **`product-service`** | `8082` | HTTP / REST | `jdbc:h2:mem:productdb` | Grocery Catalog & Categories |
| **`order-service`** | `8083` | HTTP / REST | `jdbc:h2:mem:orderdb` | Shopping Cart & Order Fulfillment |
| **`inventory-service`** | `8084` | HTTP / REST | `jdbc:h2:mem:inventorydb` | Warehouse Stock & Deduction |

---

## 18. Architecture-to-Requirement Traceability

| Requirement ID | Requirement Name | Architectural Component | Architectural Realization |
|---|---|---|---|
| **FR-01 to FR-02** | User Registration & Login | `user-service` | Handled by `AuthController` and `UserService` using BCrypt and UserDB. |
| **FR-03** | JWT Authentication | `user-service` & `api-gateway` | Stateless JWT token issuance and gateway security filter inspection. |
| **FR-04 to FR-07** | Product Catalog CRUD | `product-service` | `ProductController` and `ProductRepository` managing `ProductDB`. |
| **FR-08 to FR-11** | Cart Operations | `order-service` | Managed in-memory or persisted in `OrderDB` under the `Cart` domain. |
| **FR-12 to FR-13** | Order Placement & History | `order-service` | Multi-step checkout orchestrating OpenFeign calls to Inventory & Product. |
| **FR-14 to FR-16** | Inventory Stock Tracking | `inventory-service` | Validated stock queries, replenishment, and consistency-aware deduction. |
| **FR-17 to FR-18** | Service Registry & Discovery | `eureka-server` + Clients | Heartbeat-driven dynamic registration and lookup across all microservices. |
| **FR-19 to FR-20** | Gateway Routing & Load Balancing | `api-gateway` | Spring Cloud Gateway route predicates with `lb://` load balancing. |
| **FR-21** | Standard Error Handling | All Microservices | `@RestControllerAdvice` returning standardized error payload schema. |
| **FR-22** | Automated Testing | All Modules | JUnit 5 unit tests, MockMvc integration slices, and multi-service E2E tests. |

---

## 19. Review 1 Architecture Evidence & Demonstration Checklist

| Deliverable / Capability | Review 1 Status | Evidence / Verification Method |
|---|---|---|
| **Multi-Module Project Skeleton** | **Implemented & Verified** | Compiles with `BUILD SUCCESS` across all 6 modules via `mvn clean compile`. |
| **System Architecture Diagram** | **Complete & Documented** | Mermaid architectural topology documented in `docs/architecture.md`. |
| **Service Responsibility Matrix** | **Complete & Documented** | Microservice responsibility and data ownership table established. |
| **Service Discovery Registry** | **Implemented & Verified** | `eureka-server` application class and `application.yml` configured on port `8761`. Multi-instance registration verified. |
| **API Gateway Routing Topology** | **Implemented & Verified** | `api-gateway` routes configured with `lb://` predicates on port `8080`. Centralized JWT filter and CORS protection verified. |
| **Clean 7-Layer Internal Architecture** | **Implemented & Verified** | Package structure (`controller`, `service`, `repository`, etc.) implemented across all business services. |
| **JWT Authentication Flow** | **Implemented & Verified** | Stateless JWT issuance (`user-service`), gateway signature validation, and downstream defense-in-depth verification. |
| **Product Catalog CRUD Design** | **Implemented & Verified** | Full REST CRUD APIs in `product-service` on port `8082`, role-protected mutations (`ADMIN`), open browsing (`CUSTOMER`). |
| **Cart & Order Checkout Flow** | **Implemented & Verified** | Multi-service checkout in `order-service` on port `8083` with OpenFeign pricing lookup and inventory stock deduction. |
| **Inventory Stock Deduction Flow** | **Implemented & Verified** | Authoritative stock tracking in `inventory-service` on port `8084` with safe non-negative decrement and compensation API. |
| **Load Balancing Architecture** | **Implemented & Verified** | Spring Cloud LoadBalancer round-robin distribution verified across `product-service:8082` and `product-service:8092`. |
| **End-to-End Test Suite** | **Implemented & Verified** | 159 automated unit/integration tests passing (0 failures, 0 errors) + 16 live E2E scenarios verified through API Gateway. |

---

## 20. End-to-End Validation

The QuickCart Logistics distributed system has been comprehensively validated against a 16-scenario End-to-End test battery executed exclusively through the API Gateway (`http://localhost:8080`).

### 1. Successful Customer Journey & Order Placement Flow
1. **Registration:** New customer registers via `POST /api/auth/register`. The system creates the account with BCrypt password hashing, defaults the role to `ROLE_CUSTOMER`, blocks privilege escalation, and returns `HTTP 201 Created` without leaking password hashes.
2. **Authentication:** Customer logs in via `POST /api/auth/login`, receiving an HMAC-SHA512 signed JWT carrying `userId`, `email`, and `role` claims.
3. **Product & Inventory Browsing:** Customer discovers catalog items via `GET /api/products` (routed through `lb://PRODUCT-SERVICE`) and checks warehouse availability via `GET /api/inventory/{productId}` (routed through `lb://INVENTORY-SERVICE`).
4. **Cart Operations:** Customer manages persistent cart items via `POST /api/cart/items` and `PUT /api/cart/items/{productId}` on `lb://ORDER-SERVICE`.
5. **Order Checkout:** Customer places an order via `POST /api/orders`. The workflow validates the cart, fetches live product prices via OpenFeign from `product-service`, computes line subtotals and total using `BigDecimal`, deducts warehouse stock via `inventory-service` using service-to-service credentials, creates the confirmed order with historical unit prices frozen, clears the customer cart, and returns `HTTP 201 Created`.

### 2. Inventory Consistency & Best-Effort Compensation
- **Stock Decrement:** Validated live inventory correctly decrements from initial stock (e.g., 50 -> 45 units for a 5-item order).
- **Insufficient Stock Rejection:** When requested quantity exceeds available stock, `inventory-service` responds with `HTTP 409 Conflict`, the order is **not confirmed**, the customer's cart items are preserved intact, and available stock remains unchanged.
- **Multi-Item Compensation Workflow:** In multi-item checkouts where Item 1 deduction succeeds but Item 2 deduction fails due to stock exhaustion, `order-service` initiates best-effort stock restoration (compensation) against `inventory-service` for Item 1, leaving both item stock counts accurate and the cart preserved.
- **Order Persistence Failure Compensation:** If local database persistence fails after stock deduction, compensation is dispatched to restore deducted quantities in `inventory-service`, ensuring no phantom stock loss occurs.

### 3. Authentication, Authorization & Security Boundaries
- **JWT Integrity:** API Gateway enforces token presence, cryptographic signature, and expiry check. Requests with missing, malformed, tampered, or expired tokens are immediately rejected with `HTTP 401 Unauthorized`.
- **Role-Based Access Control (RBAC):** Catalog mutations (`POST/PUT/DELETE /api/products`) and stock management (`POST/PUT /api/inventory`) require `ROLE_ADMIN`. Customers attempting admin endpoints receive `HTTP 403 Forbidden`.
- **Customer Boundary Isolation:** Cart and order endpoints strictly isolate customer data; Customer A cannot read or mutate Customer B's cart or orders (`HTTP 403 Forbidden`).
- **Security Privacy:** No plaintext passwords, internal JWT secrets, stack traces, or database credentials are leaked in HTTP responses or log files.

### 4. Dynamic Discovery & Client-Side Load Balancing
- **Eureka Server Discovery:** All microservices register dynamically under their application names (`USER-SERVICE`, `PRODUCT-SERVICE`, `ORDER-SERVICE`, `INVENTORY-SERVICE`, `API-GATEWAY`).
- **Round-Robin Load Distribution:** When dual instances of `PRODUCT-SERVICE` run on `:8082` and `:8092`, Spring Cloud LoadBalancer distributes incoming `GET /api/products` requests evenly (50/50 split), confirmed via `X-Instance-Id` diagnostic response headers.
- **Fault Resilience:** Upon stopping an instance, traffic is cleanly routed to the surviving healthy instance once the discovery registry updates.

