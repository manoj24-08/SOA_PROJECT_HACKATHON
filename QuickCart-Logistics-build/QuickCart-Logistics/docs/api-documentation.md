# QuickCart Logistics – REST API Specification

## 1. Overview
This document specifies the REST API contracts, authentication flows, request/response structures, authorization requirements, and HTTP status codes for the microservices in **QuickCart Logistics Platform**.

---

## 2. API Gateway & Centralized Routing (`api-gateway` :8080)

The **API Gateway** acts as the single entry point for all client applications on port `8080`. External callers communicate strictly with `:8080` rather than connecting directly to backend microservice ports.

```
Client Request
      │
      ▼
API Gateway (:8080) ──► Stateless JWT Verification (401 if invalid)
      │
      ├───► /api/auth/**       ──► USER-SERVICE (:8081)       [Public Auth]
      ├───► /api/users/**      ──► USER-SERVICE (:8081)       [User Profiles]
      ├───► /api/products/**   ──► PRODUCT-SERVICE (:8082)    [Catalog Management]
      ├───► /api/inventory/**  ──► INVENTORY-SERVICE (:8084)  [Stock Operations]
      ├───► /api/cart/**       ──► ORDER-SERVICE (:8083)      [Customer Cart]
      └───► /api/orders/**     ──► ORDER-SERVICE (:8083)      [Order Checkout]
```

### Route Table & Security Rules
| Inbound Path Predicate | Destination Service | Public / Protected | Required Role / Permission |
|---|---|---|---|
| `POST /api/auth/register` | `USER-SERVICE` | Public | None |
| `POST /api/auth/login` | `USER-SERVICE` | Public | None |
| `GET /api/users/me` | `USER-SERVICE` | Protected | Authenticated (`CUSTOMER` / `ADMIN`) |
| `GET /api/products/**` | `PRODUCT-SERVICE` | Protected | Authenticated (`CUSTOMER` / `ADMIN`) |
| `POST, PUT, DELETE /api/products/**` | `PRODUCT-SERVICE` | Protected | `ADMIN` only |
| `GET /api/inventory/**` | `INVENTORY-SERVICE` | Protected | Authenticated (`CUSTOMER` / `ADMIN`) |
| `POST, PUT, /deduct /api/inventory/**` | `INVENTORY-SERVICE` | Protected | `ADMIN` only |
| `/api/cart/**` | `ORDER-SERVICE` | Protected | `CUSTOMER` (Own cart) |
| `POST /api/orders` | `ORDER-SERVICE` | Protected | `CUSTOMER` (Own checkout) |
| `GET /api/orders/**` | `ORDER-SERVICE` | Protected | `CUSTOMER` (Own) / `ADMIN` (All) |
| `GET /actuator/health` | `API-GATEWAY` | Public | Gateway / System Health Verification |

### Gateway CORS Configuration
- **Allowed Origins:** Explicit development origins: `http://localhost:3000`, `http://127.0.0.1:3000`, `http://localhost:5173`, `http://127.0.0.1:5173`, `http://localhost:8080` (Wildcard `*` disabled for credentials safety).
- **Allowed Methods:** `GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`
- **Allowed Headers:** `Authorization`, `Content-Type`
- **Allow Credentials:** `true`
- **Max Age:** 3600 seconds

### Actuator & Health Endpoints
- **Publicly Accessible:** `GET /actuator/health` (returns `{"status":"UP"}` for uptime checks).
- **Restricted / Unexposed:** Sensitive management endpoints (`/actuator/env`, `/actuator/beans`, `/actuator/mappings`, `/actuator/configprops`, `/actuator/loggers`, etc.) are not exposed over HTTP and return `404 Not Found`.

---


## 2. User & Authentication APIs (`user-service` :8081)

### 2.1 User Registration
- **Endpoint:** `POST /api/auth/register`
- **Authentication:** Public (No token required)
- **Purpose:** Registers a new customer account in the system with BCrypt password hashing. Enforces safe default role (`CUSTOMER`) to prevent privilege escalation.

#### Request Body
```json
{
  "name": "Jane Doe",
  "email": "jane.doe@quickcart.com",
  "password": "SecurePassword123"
}
```

#### Response Body (`HTTP 201 Created`)
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJqYW5lLmRvZUBmcmVzaGNhcnQuY29tIiwidXNlcklkIjoxLCJyb2xlIjoiUk9MRV9DVVNUT01FUiIsImlhdCI6MTcyNjc0NDgwMCwiZXhwIjoxNzI2ODMxMjAwfQ.xyz...",
  "type": "Bearer",
  "userId": 1,
  "name": "Jane Doe",
  "email": "jane.doe@quickcart.com",
  "role": "CUSTOMER"
}
```

#### Status Codes:
- `201 Created`: User successfully registered.
- `400 Bad Request`: Validation failure (blank name, invalid email format, password < 6 chars).
- `409 Conflict`: Email is already registered.

---

### 2.2 User Login & Token Generation
- **Endpoint:** `POST /api/auth/login`
- **Authentication:** Public (No token required)
- **Purpose:** Authenticates user credentials using BCrypt matching and generates a stateless HMAC-SHA256 signed JWT token.

#### Request Body
```json
{
  "email": "jane.doe@quickcart.com",
  "password": "SecurePassword123"
}
```

#### Response Body (`HTTP 200 OK`)
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJqYW5lLmRvZUBmcmVzaGNhcnQuY29tIiwidXNlcklkIjoxLCJyb2xlIjoiUk9MRV9DVVNUT01FUiIsImlhdCI6MTcyNjc0NDgwMCwiZXhwIjoxNzI2ODMxMjAwfQ.xyz...",
  "type": "Bearer",
  "userId": 1,
  "name": "Jane Doe",
  "email": "jane.doe@quickcart.com",
  "role": "CUSTOMER"
}
```

#### Status Codes:
- `200 OK`: Successful authentication with JWT.
- `400 Bad Request`: Missing mandatory email/password fields.
- `401 Unauthorized`: Invalid email or password (generic message prevents account enumeration).

---

### 2.3 Get User Profile by ID
- **Endpoint:** `GET /api/users/{id}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** Owner (`userId == id`) or `ADMIN`
- **Purpose:** Retrieves user profile metadata. Customers can only retrieve their own profile; users with `ADMIN` role can query any profile. Password hash is never exposed.

#### Request Headers
```http
Authorization: Bearer <JWT_TOKEN>
```

#### Response Body (`HTTP 200 OK`)
```json
{
  "userId": 1,
  "name": "Jane Doe",
  "email": "jane.doe@quickcart.com",
  "role": "CUSTOMER"
}
```

#### Status Codes:
- `200 OK`: Profile successfully retrieved.
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `403 Forbidden`: Authenticated user is not authorized to access another customer's profile.
- `404 Not Found`: User ID does not exist.

---

## 3. Product Catalog APIs (`product-service` :8082)

> **Architectural Clarification:**
> Live stock quantity is authoritatively owned and maintained by `inventory-service`. `product-service` manages catalog metadata only (`productId`, `name`, `category`, `price`).

### 3.1 Get All Products
- **Endpoint:** `GET /api/products`
- **Query Parameters:** `category` (optional, e.g. `?category=Produce`)
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** Any authenticated user (`CUSTOMER` or `ADMIN`)
- **Purpose:** Lists all grocery products or filters products by category.

#### Response Body (`HTTP 200 OK`)
```json
[
  {
    "productId": 1,
    "name": "Organic Hass Avocado",
    "category": "Produce",
    "price": 2.49
  },
  {
    "productId": 2,
    "name": "Whole Milk 1 Gallon",
    "category": "Dairy",
    "price": 3.49
  }
]
```

#### Diagnostic Response Headers (Load Balancing Verification)
- `X-Instance-Id`: Eureka instance identifier handling the request (e.g., `product-service:8082` or `product-service:8092`).
- `X-Instance-Port`: TCP port of the servicing instance (e.g., `8082` or `8092`).


#### Status Codes:
- `200 OK`: Products successfully retrieved.
- `401 Unauthorized`: Missing, invalid, or expired JWT token.

---

### 3.2 Get Product by ID
- **Endpoint:** `GET /api/products/{id}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** Any authenticated user (`CUSTOMER` or `ADMIN`)
- **Purpose:** Retrieves a single product catalog item by ID.

#### Response Body (`HTTP 200 OK`)
```json
{
  "productId": 1,
  "name": "Organic Hass Avocado",
  "category": "Produce",
  "price": 2.49
}
```

#### Status Codes:
- `200 OK`: Product found and returned.
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `404 Not Found`: Product ID does not exist.

---

### 3.3 Create Product
- **Endpoint:** `POST /api/products`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `ADMIN` role only
- **Purpose:** Creates a new grocery catalog item.

#### Request Body
```json
{
  "name": "Almond Milk 64oz",
  "category": "Dairy & Plant Milk",
  "price": 3.99
}
```

#### Response Body (`HTTP 201 Created`)
```json
{
  "productId": 3,
  "name": "Almond Milk 64oz",
  "category": "Dairy & Plant Milk",
  "price": 3.99
}
```

#### Status Codes:
- `201 Created`: Product successfully created.
- `400 Bad Request`: Validation failure (blank name/category, non-positive price).
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `403 Forbidden`: Authenticated user does not possess `ADMIN` role.

---

### 3.4 Update Product
- **Endpoint:** `PUT /api/products/{id}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `ADMIN` role only
- **Purpose:** Updates existing grocery catalog item details.

#### Request Body
```json
{
  "name": "Organic Almond Milk 64oz",
  "category": "Dairy & Plant Milk",
  "price": 4.29
}
```

#### Response Body (`HTTP 200 OK`)
```json
{
  "productId": 3,
  "name": "Organic Almond Milk 64oz",
  "category": "Dairy & Plant Milk",
  "price": 4.29
}
```

#### Status Codes:
- `200 OK`: Product successfully updated.
- `400 Bad Request`: Validation failure (blank name/category, non-positive price).
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `403 Forbidden`: Authenticated user does not possess `ADMIN` role.
- `404 Not Found`: Product ID does not exist.

---

### 3.5 Delete Product
- **Endpoint:** `DELETE /api/products/{id}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `ADMIN` role only
- **Purpose:** Removes a product catalog item.

#### Response Body (`HTTP 200 OK`)
```json
{
  "message": "Product deleted successfully"
}
```

#### Status Codes:
- `200 OK`: Product successfully deleted.
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `403 Forbidden`: Authenticated user does not possess `ADMIN` role.
- `404 Not Found`: Product ID does not exist.

---

## 4. Live Inventory & Stock APIs (`inventory-service` :8084)

> **Architectural Rule:**
> `inventory-service` is the AUTHORITATIVE OWNER of live inventory stock quantity. Live stock levels are maintained with strict transactional consistency to prevent negative stock.

### 4.1 Get All Inventory
- **Endpoint:** `GET /api/inventory`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** Any authenticated user (`CUSTOMER` or `ADMIN`)
- **Purpose:** Retrieves current stock levels for all products.

#### Response Body (`HTTP 200 OK`)
```json
[
  {
    "productId": 1,
    "availableQuantity": 50,
    "lastUpdated": "2026-09-19T16:45:00.123"
  },
  {
    "productId": 2,
    "availableQuantity": 100,
    "lastUpdated": "2026-09-19T16:45:00.456"
  }
]
```

#### Status Codes:
- `200 OK`: Inventory list successfully retrieved.
- `401 Unauthorized`: Missing, invalid, or expired JWT token.

---

### 4.2 Get Inventory by Product ID
- **Endpoint:** `GET /api/inventory/{productId}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** Any authenticated user (`CUSTOMER` or `ADMIN`)
- **Purpose:** Retrieves live stock level for a specific product.

#### Response Body (`HTTP 200 OK`)
```json
{
  "productId": 1,
  "availableQuantity": 50,
  "lastUpdated": "2026-09-19T16:45:00.123"
}
```

#### Status Codes:
- `200 OK`: Product stock successfully retrieved.
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `404 Not Found`: Inventory record for product ID does not exist.

---

### 4.3 Initialize Product Inventory
- **Endpoint:** `POST /api/inventory`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `ADMIN` role only
- **Purpose:** Creates the initial stock entry for a newly created product.

#### Request Body
```json
{
  "productId": 3,
  "availableQuantity": 100
}
```

#### Response Body (`HTTP 201 Created`)
```json
{
  "productId": 3,
  "availableQuantity": 100,
  "lastUpdated": "2026-09-19T16:45:10.789"
}
```

#### Status Codes:
- `201 Created`: Inventory record successfully initialized.
- `400 Bad Request`: Validation failure (null product ID or negative quantity).
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `403 Forbidden`: Caller lacks `ADMIN` privileges.
- `409 Conflict`: Inventory record already exists for product ID.

---

### 4.4 Update Product Stock
- **Endpoint:** `PUT /api/inventory/{productId}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `ADMIN` role only
- **Purpose:** Updates stock quantity for dark-store replenishment.

#### Request Body
```json
{
  "availableQuantity": 150
}
```

#### Response Body (`HTTP 200 OK`)
```json
{
  "productId": 3,
  "availableQuantity": 150,
  "lastUpdated": "2026-09-19T16:45:20.100"
}
```

#### Status Codes:
- `200 OK`: Stock successfully updated.
- `400 Bad Request`: Validation failure (negative quantity).
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `403 Forbidden`: Caller lacks `ADMIN` privileges.
- `404 Not Found`: Inventory record for product ID does not exist.

---

### 4.5 Safely Deduct Product Stock
- **Endpoint:** `POST /api/inventory/{productId}/deduct`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `ADMIN` role only (Used by Order Service during order placement)
- **Purpose:** Atomically and safely deducts product stock. Fails with 409 Conflict if requested amount exceeds available stock.

#### Request Body
```json
{
  "quantity": 5
}
```

#### Response Body (`HTTP 200 OK`)
```json
{
  "productId": 3,
  "availableQuantity": 145,
  "lastUpdated": "2026-09-19T16:45:30.550"
}
```

#### Status Codes:
- `200 OK`: Stock safely deducted.
- `400 Bad Request`: Invalid quantity (quantity <= 0).
- `401 Unauthorized`: Missing, invalid, or expired JWT token.
- `403 Forbidden`: Caller lacks required role.
- `404 Not Found`: Inventory record for product ID does not exist.
- `409 Conflict`: Insufficient stock available to fulfill deduction request.

---

## 5. Cart & Order APIs (`order-service` :8083)

### 5.1 Get Customer Cart
- **Endpoint:** `GET /api/cart`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `CUSTOMER` (accesses own cart)
- **Purpose:** Retrieves the current authenticated customer's shopping cart with live calculated item subtotals and cart total.

#### Response Body (`HTTP 200 OK`)
```json
{
  "cartId": 1,
  "userId": 101,
  "items": [
    {
      "productId": 1,
      "productName": "Organic Hass Avocado",
      "quantity": 2,
      "unitPrice": 2.49,
      "subtotal": 4.98
    }
  ],
  "totalAmount": 4.98,
  "updatedAt": "2026-09-19T16:55:00.123"
}
```

#### Status Codes:
- `200 OK`: Cart retrieved successfully.
- `401 Unauthorized`: Missing, invalid, or expired JWT.

---

### 5.2 Add Item to Cart
- **Endpoint:** `POST /api/cart/items`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `CUSTOMER`
- **Purpose:** Adds a product to customer's cart. If the product is already in the cart, its quantity is incremented.

#### Request Body
```json
{
  "productId": 1,
  "quantity": 2
}
```

#### Response Body (`HTTP 200 OK`)
```json
{
  "cartId": 1,
  "userId": 101,
  "items": [
    {
      "productId": 1,
      "productName": "Organic Hass Avocado",
      "quantity": 2,
      "unitPrice": 2.49,
      "subtotal": 4.98
    }
  ],
  "totalAmount": 4.98,
  "updatedAt": "2026-09-19T16:55:05.456"
}
```

#### Status Codes:
- `200 OK`: Item added/incremented successfully.
- `400 Bad Request`: Validation failure (quantity <= 0 or null productId).
- `401 Unauthorized`: Missing or invalid JWT.
- `404 Not Found`: Product ID does not exist in catalog.

---

### 5.3 Update Item Quantity in Cart
- **Endpoint:** `PUT /api/cart/items/{productId}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `CUSTOMER`
- **Purpose:** Sets the absolute quantity of an existing item in the customer's cart.

#### Request Body
```json
{
  "quantity": 5
}
```

#### Response Body (`HTTP 200 OK`)
```json
{
  "cartId": 1,
  "userId": 101,
  "items": [
    {
      "productId": 1,
      "productName": "Organic Hass Avocado",
      "quantity": 5,
      "unitPrice": 2.49,
      "subtotal": 12.45
    }
  ],
  "totalAmount": 12.45,
  "updatedAt": "2026-09-19T16:55:10.789"
}
```

#### Status Codes:
- `200 OK`: Quantity updated successfully.
- `400 Bad Request`: Validation failure (quantity <= 0).
- `401 Unauthorized`: Missing or invalid JWT.
- `404 Not Found`: Product is not currently in customer's cart.

---

### 5.4 Remove Item from Cart
- **Endpoint:** `DELETE /api/cart/items/{productId}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `CUSTOMER`
- **Purpose:** Removes a single product item from the customer's cart.

#### Response Body (`HTTP 200 OK`)
```json
{
  "cartId": 1,
  "userId": 101,
  "items": [],
  "totalAmount": 0.00,
  "updatedAt": "2026-09-19T16:55:15.100"
}
```

#### Status Codes:
- `200 OK`: Item removed successfully.
- `401 Unauthorized`: Missing or invalid JWT.
- `404 Not Found`: Product is not currently in customer's cart.

---

### 5.5 Clear Cart
- **Endpoint:** `DELETE /api/cart`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `CUSTOMER`
- **Purpose:** Clears all items from the customer's cart.

#### Response Body (`HTTP 200 OK`)
```json
{
  "cartId": 1,
  "userId": 101,
  "items": [],
  "totalAmount": 0.00,
  "updatedAt": "2026-09-19T16:55:20.200"
}
```

#### Status Codes:
- `200 OK`: Cart cleared successfully.
- `401 Unauthorized`: Missing or invalid JWT.

---

### 5.6 Place Order (Checkout)
- **Endpoint:** `POST /api/orders`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `CUSTOMER`
- **Purpose:** Executes the order placement workflow: validates cart, computes totals, deducts live stock via `Inventory Service` (using internal service-to-service `ROLE_ADMIN` authorization), creates confirmed order with locked unit prices, and clears the cart.

> **Consistency-Aware Architectural Rule:**  
> **"Order placement is consistency-aware but is not a distributed atomic transaction."**  
> If an inventory deduction fails (409 Conflict), a downstream service is unavailable (502 Bad Gateway), or local order persistence fails, the workflow executes **best-effort compensation** (restoring deducted stock in Inventory Service), rolls back the local order transaction, preserves the customer's cart, and never returns a confirmed order.

#### Response Body (`HTTP 201 Created`)
```json
{
  "orderId": 501,
  "userId": 101,
  "totalAmount": 12.45,
  "orderStatus": "CONFIRMED",
  "items": [
    {
      "orderItemId": 1,
      "productId": 1,
      "productName": "Organic Hass Avocado",
      "quantity": 5,
      "unitPrice": 2.49,
      "subtotal": 12.45
    }
  ],
  "createdAt": "2026-09-19T16:55:30.500"
}
```

#### Status Codes:
- `201 Created`: Order successfully placed and confirmed.
- `400 Bad Request`: Cart is empty.
- `401 Unauthorized`: Missing or invalid JWT.
- `404 Not Found`: One or more items no longer exist in catalog.
- `409 Conflict`: Insufficient stock in Inventory Service. Order is **not** confirmed and cart remains preserved.
- `502 Bad Gateway`: Downstream microservice (Product/Inventory) failure or persistence error. Deducted stock is compensated where possible.


---

### 5.7 Get Customer Orders
- **Endpoint:** `GET /api/orders`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** `CUSTOMER` (retrieves own orders) or `ADMIN` (retrieves all orders)
- **Purpose:** Lists order history sorted by creation date descending.

#### Response Body (`HTTP 200 OK`)
```json
[
  {
    "orderId": 501,
    "userId": 101,
    "totalAmount": 12.45,
    "orderStatus": "CONFIRMED",
    "items": [
      {
        "orderItemId": 1,
        "productId": 1,
        "productName": "Organic Hass Avocado",
        "quantity": 5,
        "unitPrice": 2.49,
        "subtotal": 12.45
      }
    ],
    "createdAt": "2026-09-19T16:55:30.500"
  }
]
```

#### Status Codes:
- `200 OK`: Orders retrieved successfully.
- `401 Unauthorized`: Missing or invalid JWT.

---

### 5.8 Get Order by ID
- **Endpoint:** `GET /api/orders/{orderId}`
- **Authentication:** Protected (Requires `Authorization: Bearer <JWT>`)
- **Authorization:** Order Owner (`userId == order.userId`) or `ADMIN`
- **Purpose:** Retrieves complete details for a specific order.

#### Response Body (`HTTP 200 OK`)
```json
{
  "orderId": 501,
  "userId": 101,
  "totalAmount": 12.45,
  "orderStatus": "CONFIRMED",
  "items": [
    {
      "orderItemId": 1,
      "productId": 1,
      "productName": "Organic Hass Avocado",
      "quantity": 5,
      "unitPrice": 2.49,
      "subtotal": 12.45
    }
  ],
  "createdAt": "2026-09-19T16:55:30.500"
}
```

#### Status Codes:
- `200 OK`: Order details retrieved successfully.
- `401 Unauthorized`: Missing or invalid JWT.
- `403 Forbidden`: Customer attempted to access another customer's order.
- `404 Not Found`: Order ID does not exist.

---

## 6. Standardized Error Response Schema

All microservices return uniform JSON error responses:

```json
{
  "timestamp": "2026-09-19T16:35:00.123",
  "status": 409,
  "error": "Conflict",
  "message": "Insufficient stock in Inventory Service to fulfill order",
  "path": "/api/orders"
}
```
