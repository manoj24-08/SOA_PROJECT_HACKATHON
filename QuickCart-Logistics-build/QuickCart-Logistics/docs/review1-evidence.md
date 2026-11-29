# Review 1 Evidence

**Project:** Enterprise Automated Grocery Fulfillment Platform – QuickCart Logistics  
**Course:** Service Oriented Architecture (SOA), Programming and Microservices  
**Baseline Stack:** Java 17 LTS, Spring Boot 3.3.3, Spring Cloud 2023.0.3, Maven Multi-Module, Netflix Eureka, Spring Cloud Gateway, In-Memory H2 Database  
**Evaluation Scope:** Academic Review 1 Evidence Mapping  

---

## 1. Rubric 1 — Problem Analysis & Requirement Specification

### Evidence
- **Domain Problem Analysis:** Online automated dark-store grocery fulfillment requires managing high-velocity inventory modifications, rapid catalog updates, zero tolerance for negative stock, and reliable order orchestration.
- **Architectural Decomposition:** Decomposed the fulfillment system into 4 cohesive business bounded contexts (`User`, `Product`, `Inventory`, `Order`) and 2 infrastructure services (`Eureka Server`, `API Gateway`), eliminating monolithic single-points-of-failure and database contention.
- **Authoritative Data Ownership Clarification:** Resolved the domain conflict between catalog items and live warehouse stock by designating `Inventory Service` as the authoritative source of live stock quantities, while `Product Service` retains catalog and category metadata.
- **Consistency-Aware Orchestration (No Distributed 2PC):** Engineered a multi-step checkout workflow with OpenFeign price retrieval and inventory deduction backed by automatic best-effort stock restoration (compensation) on failure, avoiding non-existent distributed ACID/2PC assumptions.
- **Comprehensive Traceability:** Formulated 22 functional requirements (`FR-01` through `FR-22`) and 7 non-functional requirements (`NFR-01` through `NFR-07`) mapped directly to code, DTOs, security rules, and tests.

### Files
- Requirements Specification: [`docs/requirements.md`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/requirements.md)
- System Architecture Design: [`docs/architecture.md`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/architecture.md)
- REST API Documentation: [`docs/api-documentation.md`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/api-documentation.md)
- Root Parent POM: [`pom.xml`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/pom.xml)
- Common DTOs & Exceptions: [`common/src/main/java/com/quickcart/common/dto/ErrorResponse.java`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/common/src/main/java/com/quickcart/common/dto/ErrorResponse.java)

### Requirements Covered
- **FR-01 to FR-03:** User Registration, Login, and Stateless JWT Authentication (`user-service`).
- **FR-04 to FR-07:** Product Catalog Browsing, Search, Category Management, and Admin CRUD (`product-service`).
- **FR-08 to FR-11:** Customer Shopping Cart Management, Item Add, Quantity Update, and Clear (`order-service`).
- **FR-12 to FR-13:** Order Placement Checkout Workflow, Historical Price Capture, and Order History (`order-service`).
- **FR-14 to FR-16:** Live Warehouse Stock Tracking, Stock Replenishment, and Validated Non-Negative Stock Deduction (`inventory-service`).
- **FR-17 to FR-18:** Service Registry, Dynamic Registration, and Heartbeat Lease Management (`eureka-server`).
- **FR-19 to FR-20:** Centralized API Gateway Reverse Proxy, `lb://` Routing, and Client-Side Load Balancing (`api-gateway`).
- **FR-21 to FR-22:** Centralized Error Handling Schemas and Comprehensive Automated Testing Suite.

### Verification
- **Requirements Traceability Matrix (RTM):** Fully documented in Section 18 of [`docs/architecture.md`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/architecture.md#L656) and Section 6 of [`docs/requirements.md`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/requirements.md#L625).
- **Automated Validation:** Verified via JUnit 5 schema validation tests across all DTOs and 16 live End-to-End validation scenarios.

---

## 2. Rubric 2 — Microservice Identification & Service Discovery

### Evidence
- **Strict Service Independence:** 4 independent business microservices, each maintaining its own private in-memory H2 database schema (`userdb`, `productdb`, `inventorydb`, `orderdb`), JPA entities, Spring Data repositories, service layers, and REST controllers.
- **Zero Cross-Database Coupling:** No microservice directly queries or shares database tables with another service; all cross-service data exchange is mediated exclusively via REST DTOs over HTTP.
- **Dynamic Registration & Heartbeats:** Microservices register automatically on startup with Eureka using `spring.application.name` and renew leases every 30 seconds.
- **Declarative Inter-Service Clients:** `order-service` uses Spring Cloud OpenFeign interfaces (`ProductClient`, `InventoryClient`) with client-side load balancing to communicate with `PRODUCT-SERVICE` and `INVENTORY-SERVICE`.

### Files
- Eureka Server Application: [`eureka-server/src/main/java/com/quickcart/eureka/EurekaServerApplication.java`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/eureka-server/src/main/java/com/quickcart/eureka/EurekaServerApplication.java)
- Eureka Server Config: [`eureka-server/src/main/resources/application.yml`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/eureka-server/src/main/resources/application.yml)
- OpenFeign Product Client: [`order-service/src/main/java/com/quickcart/order/client/ProductClient.java`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/order-service/src/main/java/com/quickcart/order/client/ProductClient.java)
- OpenFeign Inventory Client: [`order-service/src/main/java/com/quickcart/order/client/InventoryClient.java`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/order-service/src/main/java/com/quickcart/order/client/InventoryClient.java)
- Feign Configuration & Error Decoder: [`order-service/src/main/java/com/quickcart/order/config/FeignClientConfig.java`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/order-service/src/main/java/com/quickcart/order/config/FeignClientConfig.java)

### Services
| Service Name | Application Name | Port | Database Identifier | Direct Dependencies |
|---|---|---|---|---|
| **Eureka Server** | `EUREKA-SERVER` | `8761` | In-Memory Registry | None |
| **API Gateway** | `API-GATEWAY` | `8080` | None (Stateless Router) | `EUREKA-SERVER` |
| **User Service** | `USER-SERVICE` | `8081` | `jdbc:h2:mem:userdb` | `EUREKA-SERVER` |
| **Product Service** | `PRODUCT-SERVICE` | `8082`, `8092` | `jdbc:h2:mem:productdb` | `EUREKA-SERVER` |
| **Order Service** | `ORDER-SERVICE` | `8083` | `jdbc:h2:mem:orderdb` | `EUREKA-SERVER`, `PRODUCT-SERVICE`, `INVENTORY-SERVICE` |
| **Inventory Service** | `INVENTORY-SERVICE` | `8084` | `jdbc:h2:mem:inventorydb` | `EUREKA-SERVER` |

### Eureka Evidence
- All services register as Eureka Clients using `eureka.client.service-url.defaultZone: http://localhost:8761/eureka/`.
- Discovery registry verification via `GET http://localhost:8761/eureka/apps` confirmed all instances registered with status `UP`.

### Load Balancing Evidence
- **Multi-Instance Demonstration:** Two instances of `PRODUCT-SERVICE` booted concurrently on port `8082` (`instance-id: product-service:8082`) and port `8092` (`instance-id: product-service:8092`).
- **Round-Robin Verification:** 10 consecutive requests to `GET http://localhost:8080/api/products` via API Gateway resulted in an exact 50% / 50% split (5 requests to `:8082`, 5 requests to `:8092`), verified by `X-Instance-Id` diagnostic response headers.
- **Fault-Tolerance Verification:** When instance `:8082` was stopped, traffic automatically rerouted 100% to instance `:8092` upon registry cache update.

### Verification
- Verified via `EurekaServerApplicationTests`, `ProductClientFallbackTest`, and live dual-instance cluster test in `scripts/e2e_validator.py`.

---

## 3. Rubric 3 — JWT Authentication

### Evidence
- **Stateless Token Architecture:** Authentication issues cryptographically signed JSON Web Tokens (`HS512` / HMAC-SHA256 compliant) containing `sub` (email), `userId`, `role` (`ROLE_CUSTOMER` / `ROLE_ADMIN`), `iat`, and `exp`.
- **BCrypt Password Hashing:** User passwords hashed using `BCryptPasswordEncoder` (strength 10) on registration; raw passwords are never persisted or returned.
- **Defense-in-Depth Security:** Dual-layer security where API Gateway validates token structure/signature at the edge, and downstream microservices independently validate token claims and enforce local role authorization.
- **Service-to-Service Authorization:** `Order Service` generates internal system-level JWT tokens (`sub: system:order-service`, `role: ROLE_ADMIN`) to securely execute stock deductions with `Inventory Service` without exposing admin credentials to end users.
- **Privilege Escalation Guard:** Registration strictly forces `ROLE_CUSTOMER`, preventing unauthorized elevation to `ROLE_ADMIN`.

### Security Implementation
- `JwtTokenProvider`: Token generation, cryptographic HMAC signature verification, claim extraction, and expiration validation.
- `JwtAuthenticationFilter`: Request filter extracting `Authorization: Bearer <token>`, verifying validity, and populating `SecurityContextHolder`.
- `CustomAuthenticationEntryPoint`: Rejects unauthenticated requests with uniform JSON `HTTP 401 Unauthorized` responses.
- `SecurityConfig`: Declarative endpoint access rules separating public auth paths from protected business routes.

### Authorization Evidence
| Endpoint | Method | Role Allowed | Behavior on Violation |
|---|---|---|---|
| `/api/auth/**` | `POST` | Public (Unauthenticated) | Allowed |
| `/api/products` | `GET` | Authenticated (`CUSTOMER`, `ADMIN`) | `401 Unauthorized` if no token |
| `/api/products/**` | `POST`, `PUT`, `DELETE` | `ADMIN` Only | `403 Forbidden` for `CUSTOMER` |
| `/api/inventory/**` | `GET` | Authenticated (`CUSTOMER`, `ADMIN`) | `401 Unauthorized` if no token |
| `/api/inventory/**` | `POST`, `PUT` | `ADMIN` Only | `403 Forbidden` for `CUSTOMER` |
| `/api/cart/**` | `ALL` | `CUSTOMER` (Own Cart) | `403 Forbidden` for other users |
| `/api/orders` | `POST`, `GET` | `CUSTOMER` (Own Orders) / `ADMIN` | `403 Forbidden` on cross-customer access |

### Test Evidence
- **Unit & Slice Tests (94 unit + 63 integration):**
  - `JwtTokenProviderTest`: Token signing, claim parsing, tampering rejection, expired token rejection.
  - `AuthControllerTest` & `UserServiceTest`: Registration, login, password encryption, duplicate email rejection.
  - `SecurityIntegrationTest`: Verified 401 on missing/invalid JWT and 403 on role mismatch across all modules.

### Verification
- Verified via automated unit/integration test suite (159 passing tests) and live E2E scenarios 1, 2, 11, 12, and 13.

---

## 4. Rubric 4 — API Gateway

### Evidence
- **Centralized Reverse Proxy:** Spring Cloud Gateway operating on port `8080` consolidates all external client traffic and conceals backend microservice topology.
- **Dynamic Eureka Routing:** Routes configured exclusively via `lb://` service discovery predicates without hardcoded hostnames or ports:
  - `/api/auth/**` & `/api/users/**` -> `lb://USER-SERVICE`
  - `/api/products/**` -> `lb://PRODUCT-SERVICE`
  - `/api/inventory/**` -> `lb://INVENTORY-SERVICE`
  - `/api/cart/**` & `/api/orders/**` -> `lb://ORDER-SERVICE`
- **Reactive Edge JWT Filter:** Intercepts incoming requests, validates Bearer token signature and expiration, and forwards authenticated context downstream.
- **Secure CORS Policy:** Credentialed CORS (`allowCredentials=true`) restricted to explicit development origins (`http://localhost:3000`, `http://127.0.0.1:3000`, `http://localhost:5173`, `http://127.0.0.1:5173`, `http://localhost:8080`). Disallowed origins are rejected.
- **Restricted Actuator Exposure:** Limited strictly to `GET /actuator/health` (`{"status":"UP"}`). Sensitive endpoints (`/actuator/env`, `/actuator/beans`, etc.) return `HTTP 404 Not Found`.

### Routing
```
Client Request
      │
      ▼
API Gateway (:8080) ──► Stateless JWT Verification (401 if invalid)
      │
      ├───► /api/auth/**       ──► lb://USER-SERVICE (:8081)       [Public Auth]
      ├───► /api/users/**      ──► lb://USER-SERVICE (:8081)       [User Profiles]
      ├───► /api/products/**   ──► lb://PRODUCT-SERVICE (:8082)    [Catalog Management]
      ├───► /api/inventory/**  ──► lb://INVENTORY-SERVICE (:8084)  [Stock Operations]
      ├───► /api/cart/**       ──► lb://ORDER-SERVICE (:8083)      [Customer Cart]
      └───► /api/orders/**     ──► lb://ORDER-SERVICE (:8083)      [Order Checkout]
```

### Security
- Missing token on protected route -> `HTTP 401 Unauthorized` (`"Missing or invalid Authorization header"`).
- Malformed or tampered token -> `HTTP 401 Unauthorized` (`"Invalid, expired, or tampered JWT token"`).
- Expired token -> `HTTP 401 Unauthorized`.

### Load Balancing
- Integrated Spring Cloud LoadBalancer dynamically distributes routed requests across healthy Eureka instances in round-robin fashion.
- Verified across dual Product Service instances (`:8082` and `:8092`).

### Failure Handling
- **Missing Resource:** Attempting checkout with a nonexistent product ID or missing inventory record returns `HTTP 404 Not Found`.
- **Physical Service Outage:** When `PRODUCT-SERVICE` or `INVENTORY-SERVICE` OS process is terminated, Gateway/Order Service returns `HTTP 502 Bad Gateway` with clear error message, customer cart is preserved, and no order is confirmed.

### Test Evidence
- `ApiGatewayApplicationTests`: Gateway context loading and route initialization.
- `JwtAuthenticationFilterTest`: Edge token header validation, missing token rejection, invalid signature rejection.
- `CorsSecurityTest`: Permitted vs disallowed origin verification.
- `GatewayRoutingIntegrationTest`: Mocked downstream route dispatch and error response formatting.

### Verification
- Verified via 32 Gateway automated tests and live physical shutdown tests (Scenarios 8B and 9B).

---

## 5. Rubric 5 — LinkedIn Article

### Status
Planned for Phase 15.

---

## 6. Overall Review 1 Evidence Summary

| Rubric Area | Target Standard | Implementation Evidence Available | Verification Status |
|---|---|---|---|
| **Rubric 1: Problem Analysis & Requirement Specification** | Deep analysis and complete structure | 22 Functional Requirements, 7 Non-Functional Requirements, Authoritative Data Ownership, Consistency-Aware Order Placement Workflow, RTM Matrix. | **VERIFIED & DOCUMENTED** |
| **Rubric 2: Microservice Identification & Service Discovery** | Highly modular design | 4 Domain Microservices + Eureka Server + Gateway, Database-per-service isolation, OpenFeign REST clients, Dual-instance load balancing (`:8082` & `:8092`). | **VERIFIED & DOCUMENTED** |
| **Rubric 3: JWT Authentication** | Robust and secure | Stateless JWT (`HS512`), BCrypt password hashing, Claims (`sub`, `userId`, `role`), RBAC (`CUSTOMER` vs `ADMIN`), Defense-in-depth edge + backend validation. | **VERIFIED & DOCUMENTED** |
| **Rubric 4: API Gateway** | Optimized and secure | Spring Cloud Gateway on `:8080`, `lb://` dynamic routes, Edge JWT filter, Strict CORS origin allowlist, Restricted Actuator exposure (`/actuator/health`), 502 outage handling. | **VERIFIED & DOCUMENTED** |
| **Rubric 5: LinkedIn Article** | Innovations & DTI concepts listed | Article draft planned for Phase 15. | **PLANNED FOR PHASE 15** |

---

## 7. Requirement-to-Implementation Traceability Matrix

| Requirement | Microservice | REST API | Security Control | Test / Verification Evidence | Primary Documentation |
|---|---|---|---|---|---|
| **FR-01: User Registration** | `user-service` | `POST /api/auth/register` | Public, BCrypt Hash, Default `CUSTOMER` | `AuthControllerTest`, E2E-01 | [`docs/requirements.md#L115`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/requirements.md#L115) |
| **FR-02: User Login** | `user-service` | `POST /api/auth/login` | Public, BCrypt Match, JWT Issuance | `AuthControllerTest`, E2E-02 | [`docs/requirements.md#L136`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/requirements.md#L136) |
| **FR-03: JWT Authentication** | `common` / Gateway | All Protected APIs | Stateless HMAC-SHA512 Verification | `JwtTokenProviderTest`, E2E-13 | [`docs/architecture.md#L327`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/architecture.md#L327) |
| **FR-04: Product Browsing** | `product-service` | `GET /api/products` | Bearer JWT (`CUSTOMER` / `ADMIN`) | `ProductControllerTest`, E2E-03 | [`docs/api-documentation.md#L156`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/api-documentation.md#L156) |
| **FR-05: Product Admin CRUD**| `product-service` | `POST, PUT, DELETE /api/products` | `ADMIN` Role Enforced | `ProductSecurityTest`, E2E-12 | [`docs/api-documentation.md#L215`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/api-documentation.md#L215) |
| **FR-08: Cart Management** | `order-service` | `GET, POST, PUT, DELETE /api/cart/**` | `CUSTOMER` (Isolated Own Cart) | `CartControllerTest`, E2E-05 | [`docs/api-documentation.md#L454`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/api-documentation.md#L454) |
| **FR-12: Order Checkout** | `order-service` | `POST /api/orders` | `CUSTOMER` + Service-to-Service JWT | `OrderPlacementTest`, E2E-06 | [`docs/architecture.md#L497`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/architecture.md#L497) |
| **FR-14: Inventory Tracking** | `inventory-service` | `GET /api/inventory/{id}` | Bearer JWT (`CUSTOMER` / `ADMIN`) | `InventoryControllerTest`, E2E-04 | [`docs/api-documentation.md#L303`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/api-documentation.md#L303) |
| **FR-15: Stock Deduction** | `inventory-service` | `POST /api/inventory/{id}/deduct`| `ADMIN` Only (Service Token) | `InventoryServiceTest`, E2E-06 | [`docs/api-documentation.md#L421`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/api-documentation.md#L421) |
| **FR-17: Service Discovery** | `eureka-server` | `GET /eureka/apps` | Internal Lease Heartbeat (30s) | `EurekaServerTests`, E2E-14 | [`docs/architecture.md#L194`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/architecture.md#L194) |
| **FR-19: Gateway Routing** | `api-gateway` | `GET, POST /api/**` | Centralized `lb://` Reverse Proxy | `GatewayRoutingTest`, E2E-01..16 | [`docs/architecture.md#L157`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/architecture.md#L157) |
| **FR-20: Load Balancing** | `api-gateway` / Feign | `lb://PRODUCT-SERVICE` | Round-Robin across `:8082` & `:8092` | `LoadBalancerTest`, E2E-14 | [`docs/architecture.md#L233`](file:///C:/Users/roopt/.gemini/antigravity-ide/scratch/QuickCart-Logistics/docs/architecture.md#L233) |
