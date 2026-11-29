# QuickCart Logistics – Enterprise Automated Grocery Fulfillment Platform

> **Course:** Service Oriented Architecture (SOA), Programming and Microservices  
> **Phase:** Academic Review 1 – Multi-Module Skeleton & Infrastructure Setup

---

## 📌 Project Overview
**QuickCart Logistics** is an enterprise-grade automated grocery fulfillment microservices platform built with **Java 17**, **Spring Boot 3.3.x**, and **Spring Cloud 2023.x**.

The system is architected as a decoupled, multi-module Maven project following standard Service-Oriented Architecture (SOA) and Microservice design patterns.

---

## 🏗️ Multi-Module Project Structure

```
QuickCart-Logistics/
├── pom.xml                   # Root Parent POM (BOM management)
├── README.md                 # Project Overview & Quickstart Guide
├── docs/                     # Academic Documentation
│   ├── requirements.md       # Detailed Functional & Non-Functional Specs
│   └── architecture.md       # High-Level Architecture & Design Patterns
├── eureka-server/            # Netflix Eureka Service Discovery Registry (:8761)
├── api-gateway/              # Spring Cloud API Gateway (:8080)
├── user-service/             # User Management & Auth Service (:8081)
├── product-service/          # Catalog & Category Service (:8082)
├── order-service/            # Cart & Order Processing Service (:8083)
└── inventory-service/        # Stock & Warehouse Service (:8084)
```

---

## ⚙️ Technology Stack

- **Language:** Java 17 (LTS)
- **Framework:** Spring Boot `3.3.3`
- **Microservices Infrastructure:** Spring Cloud `2023.0.3`
  - Spring Cloud Netflix Eureka Server / Client
  - Spring Cloud Gateway
  - Spring Cloud OpenFeign
- **Persistence:** Spring Data JPA + H2 In-Memory Database (Isolated per service)
- **Build & Dependency Tool:** Apache Maven

---

## 🚀 Port Allocation & Microservices

| Service Name | Port | Base Path | Role |
|--------------|------|-----------|------|
| `eureka-server` | `8761` | `/` | Service Registry & Discovery Dashboard |
| `api-gateway` | `8080` | `/api/**` | Centralized Entrypoint & Routing |
| `user-service` | `8081` | `/api/users`, `/api/auth` | User Profile & Authentication Management |
| `product-service` | `8082` | `/api/products`, `/api/categories` | Product Catalog Management |
| `order-service` | `8083` | `/api/orders`, `/api/cart` | Cart & Order Orchestration |
| `inventory-service` | `8084` | `/api/inventory` | Stock Tracking & Reservation |

---

## 📂 Layered Architecture Pattern

All business services (`user-service`, `product-service`, `order-service`, `inventory-service`) follow a uniform 7-tier architecture:

```
com.quickcart.<service>/
├── controller/    # HTTP REST endpoints (@RestController)
├── service/       # Business logic layer (@Service)
├── repository/    # Database queries & Spring Data JPA (@Repository)
├── entity/        # Relational database models (@Entity)
├── dto/           # Request/Response data contracts
├── exception/     # Global error handling (@ControllerAdvice)
└── config/        # Service-level configuration classes
```

---

## 🛠️ Build & Local Deployment

### 1. Build Fat JARs
```bash
mvn clean package -DskipTests
```

### 2. Automated One-Command Cluster Startup (PowerShell)
```powershell
.\scripts\start-services.ps1
```

### 3. Run Deployment Smoke Test
```powershell
.\scripts\smoke-test.ps1
```

### 4. Stop All Services
```powershell
.\scripts\stop-services.ps1
```

---

## 🧭 Service Endpoints & Dashboards

- **Eureka Discovery Dashboard:** [http://localhost:8761](http://localhost:8761)
- **API Gateway Central Entrypoint:** [http://localhost:8080](http://localhost:8080)
- **API Gateway Health Check:** [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)

For comprehensive local deployment and operational details, see [`docs/deployment.md`](docs/deployment.md).


