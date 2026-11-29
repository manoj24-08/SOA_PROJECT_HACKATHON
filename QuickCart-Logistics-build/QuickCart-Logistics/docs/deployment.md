# QuickCart Logistics — Local Deployment & Runbook Guide (Phase 13)

**Document Type:** Local Deployment Specification & Operations Runbook  
**Course:** Service Oriented Architecture (SOA), Programming and Microservices  
**Baseline Stack:** Java 17 LTS, Spring Boot 3.3.3, Spring Cloud 2023.0.3, Maven Multi-Module, Netflix Eureka, Spring Cloud Gateway, In-Memory H2 Database  
**Deployment Target:** Academic Review 1 Local Cluster  

---

## 1. Prerequisites & Environment Setup

Before building or launching the QuickCart Logistics platform, ensure the host machine meets the following requirements:

### 1.1 Software & Toolchain Requirements

| Component | Minimum Version | Recommended Version | Verification Command |
|---|---|---|---|
| **Java Development Kit (JDK)** | Java 17 LTS | OpenJDK 17.0.x / 21 LTS | `java -version` |
| **Apache Maven** | 3.8.x | 3.9.x | `mvn -v` |
| **Operating System** | Windows 10/11, macOS, or Linux | Windows 11 / Linux x86_64 | `systeminfo` / `uname -a` |
| **Shell / Scripting** | PowerShell 5.1+ / Bash | PowerShell 7+ or Bash | `$PSVersionTable` |

### 1.2 Required Network Port Allocations

Ensure the following 7 TCP ports are free and unblocked on `localhost`:

| Port | Service Component | Protocol / Runtime | Primary Function |
|---|---|---|---|
| **`8761`** | `eureka-server` | HTTP / Tomcat | Central Service Discovery Registry & Dashboard |
| **`8080`** | `api-gateway` | HTTP / Reactive Netty | Single Entrypoint Reverse Proxy & Edge JWT Verification |
| **`8081`** | `user-service` | HTTP / Tomcat | User Registration, Login & JWT Issuance |
| **`8082`** | `product-service` (Inst 1) | HTTP / Tomcat | Primary Product Catalog Service |
| **`8092`** | `product-service` (Inst 2) | HTTP / Tomcat | Secondary Product Catalog Service (Load Balancing Demonstration) |
| **`8083`** | `order-service` | HTTP / Tomcat | Shopping Cart & Order Orchestration Service |
| **`8084`** | `inventory-service` | HTTP / Tomcat | Authoritative Warehouse Stock & Non-Negative Deduction |

### 1.3 Environment Variables

All microservices provide secure development defaults while supporting configuration overrides via external environment variables:

| Variable Name | Default Value | Description |
|---|---|---|
| `QUICKCART_JWT_SECRET` | *(Standard 256+ bit dev key)* | Externalized HMAC signing secret used by User Service, Gateway, and Backend Services. |
| `EUREKA_SERVER_URL` | `http://localhost:8761/eureka/` | Service discovery registry endpoint. |

> [!CAUTION]
> **Secret Management Security Rule:** Never hard-code production credentials or expose real production secrets in documentation, repository commits, or log files. Production deployments must inject secrets securely via environment variables or secret vaults.

---

## 2. Multi-Module Build Instructions

The QuickCart Logistics project is built from the root POM, which orchestrates compilation and packaging across all modules in topological dependency order.

### 2.1 Complete Build & Compilation Command

From the root project directory (`QuickCart-Logistics/`):

```bash
mvn clean package -DskipTests
```

### 2.2 Expected Successful Build Output

```
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Summary for QuickCart Logistics Platform 1.0.0-SNAPSHOT:
[INFO] 
[INFO] QuickCart Logistics Platform ....................... SUCCESS [  0.002 s]
[INFO] Eureka Server ...................................... SUCCESS [  2.041 s]
[INFO] API Gateway ........................................ SUCCESS [  0.398 s]
[INFO] User Service ....................................... SUCCESS [  0.419 s]
[INFO] Product Service .................................... SUCCESS [  0.336 s]
[INFO] Order Service ...................................... SUCCESS [  0.431 s]
[INFO] Inventory Service .................................. SUCCESS [  0.363 s]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

### 2.3 Artifact Locations

The packaged executable Spring Boot fat JARs are located in their respective `target/` directories:
- `eureka-server/target/eureka-server-1.0.0-SNAPSHOT.jar`
- `api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar`
- `user-service/target/user-service-1.0.0-SNAPSHOT.jar`
- `product-service/target/product-service-1.0.0-SNAPSHOT.jar`
- `order-service/target/order-service-1.0.0-SNAPSHOT.jar`
- `inventory-service/target/inventory-service-1.0.0-SNAPSHOT.jar`

---

## 3. Recommended Service Startup Sequence

Microservices must be started in the exact sequence outlined below to ensure dependency readiness and avoid transient registry lookup failures.

```mermaid
graph TD
    Step1["1. Eureka Server (:8761)<br/>Wait 6-8s for registry readiness"] --> Step2["2. User Service (:8081)"]
    Step2 --> Step3["3. Product Service Instance 1 (:8082)"]
    Step3 --> Step4["4. Product Service Instance 2 (:8092)<br/>(Optional Load Balancing Replica)"]
    Step4 --> Step5["5. Inventory Service (:8084)"]
    Step5 --> Step6["6. Order Service (:8083)"]
    Step6 --> Step7["7. API Gateway (:8080)<br/>Wait 15-20s for Eureka discovery sync"]
```

### 3.1 Manual Startup Commands

Open separate terminal windows for each service and execute:

#### Terminal 1 — Eureka Server
```bash
cd eureka-server
java -jar target/eureka-server-1.0.0-SNAPSHOT.jar
```
*(Wait 6–8 seconds until log indicates `Started EurekaServerApplication` on port 8761)*

#### Terminal 2 — User Service
```bash
cd user-service
java -jar target/user-service-1.0.0-SNAPSHOT.jar
```

#### Terminal 3 — Product Service (Instance 1)
```bash
cd product-service
java -jar target/product-service-1.0.0-SNAPSHOT.jar
```

#### Terminal 4 — Product Service (Instance 2 — Load Balancing)
```bash
cd product-service
java -Dserver.port=8092 -jar target/product-service-1.0.0-SNAPSHOT.jar
```

#### Terminal 5 — Inventory Service
```bash
cd inventory-service
java -jar target/inventory-service-1.0.0-SNAPSHOT.jar
```

#### Terminal 6 — Order Service
```bash
cd order-service
java -jar target/order-service-1.0.0-SNAPSHOT.jar
```

#### Terminal 7 — API Gateway
```bash
cd api-gateway
java -jar target/api-gateway-1.0.0-SNAPSHOT.jar
```
*(Wait 15–20 seconds for API Gateway to synchronize its Eureka discovery cache)*

---

## 4. Automated Startup & Shutdown Scripts

To simplify local deployment for academic evaluation and reproducible demonstrations, automated PowerShell scripts are provided under `scripts/`.

### 4.1 One-Command Startup (`scripts/start-services.ps1`)

Launches all 7 microservice instances in the correct sequence with automatic health verification and background process tracking:

```powershell
.\scripts\start-services.ps1
```

**Parameters supported:**
- `-BuildFirst`: Automatically rebuilds all module JARs before launching (`mvn clean package -DskipTests`).
- `-IncludeSecondaryProductInstance $true/$false`: Toggles the second `PRODUCT-SERVICE` instance on port 8092 (default is `$true`).

### 4.2 One-Command Shutdown (`scripts/stop-services.ps1`)

Gracefully terminates all active QuickCart Logistics listeners on ports `8761`, `8080`, `8081`, `8082`, `8083`, `8084`, and `8092`:

```powershell
.\scripts\stop-services.ps1
```

### 4.3 Deployment Smoke Test (`scripts/smoke-test.ps1`)

Executes a complete end-to-end smoke test validating Eureka, Gateway health, user registration, JWT login, product browsing, inventory querying, cart lifecycle, and order lookup:

```powershell
.\scripts\smoke-test.ps1
```

---

## 5. Deployment Verification & Diagnostics

### 5.1 Eureka Service Discovery Verification
- Open web browser to **[http://localhost:8761](http://localhost:8761)**.
- Confirm the following applications appear under **"Instances currently registered with Eureka"**:
  - `API-GATEWAY` (1 instance: `:8080`)
  - `USER-SERVICE` (1 instance: `:8081`)
  - `PRODUCT-SERVICE` (2 instances: `:8082`, `:8092`)
  - `ORDER-SERVICE` (1 instance: `:8083`)
  - `INVENTORY-SERVICE` (1 instance: `:8084`)

### 5.2 API Gateway Health Verification
Query the public actuator health endpoint:

```bash
curl http://localhost:8080/actuator/health
```
**Expected Response:**
```json
{"status":"UP"}
```

### 5.3 Client-Side Load Balancing Verification
Send repeated requests to the Product catalog through the Gateway:

```bash
curl -i -H "Authorization: Bearer <CUSTOMER_JWT>" http://localhost:8080/api/products
```
**Expected Diagnostic Headers:**
- Response headers will alternate between `X-Instance-Id: product-service:8082` and `X-Instance-Id: product-service:8092` in round-robin fashion.

---

## 6. Known Deployment Limitations (Review 1 Baseline)

1. **In-Memory H2 Relational Persistence:** Each microservice maintains its own private in-memory database (`jdbc:h2:mem:<name>`). State is reset upon process restart. Persistent database engines (e.g., PostgreSQL) will be configured in subsequent production phases.
2. **Synchronous REST & OpenFeign:** Cross-service orchestration uses synchronous REST over HTTP with best-effort compensation. Distributed message queues (Kafka/RabbitMQ) and asynchronous sagas are out-of-scope for Review 1.
3. **Eureka Cache Latency:** When an instance is stopped or restarted, Eureka and Gateway caches take approximately 15–30 seconds to reflect topology updates.
4. **Scope Exclusions:** External frontend web clients, third-party payment gateways, email/SMS notification dispatchers, Redis caching clusters, and Docker/Kubernetes container orchestration are explicitly excluded per Review 1 specifications.
