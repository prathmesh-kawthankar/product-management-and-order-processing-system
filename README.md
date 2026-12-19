# Product Management & Order Processing System

Backend REST API built with **Java 25**, **Spring Boot 4.2.0**, **Spring Data JPA / Hibernate**, **Spring Security (JWT)**, **Flyway**, and **MySQL 8.0** for product catalog management, shopping carts, delivery addresses, role-based access control, and transactional order checkout with inventory validation.

---

## Table of Contents
1. [Features & Role Model](#features--role-model)
2. [Technology Stack](#technology-stack)
3. [Architecture](#architecture)
4. [MySQL 8.0 Setup](#mysql-80-setup)
5. [Configuration & Startup](#configuration--startup)
6. [Database Schema](#database-schema)
7. [Authentication & Super Admin Bootstrap](#authentication--super-admin-bootstrap)
8. [Inventory Validation & Concurrency Strategy](#inventory-validation--concurrency-strategy)
9. [API Endpoints](#api-endpoints)
10. [Sample API Requests](#sample-api-requests)
11. [Running Tests](#running-tests)
12. [Known Limitations](#known-limitations)

---

## Features & Role Model

Three roles are seeded by Flyway migration (`V2__seed_roles.sql`):

| Role | Capabilities |
| :--- | :--- |
| **`USER`** | Register/login, browse categories and enabled products (with category filtering), manage personal cart, manage personal delivery addresses, place orders via checkout, view own order history and order details. |
| **`ADMIN`** | All authenticated user capabilities plus product lifecycle management (`POST`, `PUT`, price updates, enable/disable status, category assignment) and non-negative inventory management. Cannot manage users, roles, categories, or view all customers' orders. |
| **`SUPER_ADMIN`** | All `ADMIN` capabilities plus user management (list, view, update name/enabled status), role assignment (`USER`, `ADMIN`, `SUPER_ADMIN`), category CRUD (with referential integrity checks on delete), and viewing/filtering all orders. |

---

## Technology Stack

- **Language:** Java 25
- **Build Tool:** Maven
- **Framework:** Spring Boot 4.2.0 (`spring-boot-starter-webmvc`)
- **Persistence:** Spring Data JPA, Hibernate ORM, Flyway (`flyway-mysql`)
- **Database:** MySQL 8.0 (`product_management_db`) for runtime; H2 (`MODE=MySQL`) for automated tests
- **Security:** Stateless HMAC-SHA256 JWT authentication, BCrypt password hashing, method- and URL-level RBAC
- **Validation & Error Handling:** Jakarta Bean Validation (`@Valid`) and `@RestControllerAdvice` (`GlobalExceptionHandler`)

---

## Architecture

```text
src/main/java/com/orderprocessing/
├── config/          # SecurityConfig, JwtProperties, BootstrapProperties, SuperAdminBootstrapRunner
├── controller/      # REST controllers (Auth, Catalog, Cart, Address, Order, Admin*, SuperAdmin*)
├── dto/
│   ├── request/     # Validated request records
│   └── response/    # API response records & PagedResponse<T>
├── entity/          # JPA entities mapped to MySQL tables
├── enums/           # RoleName, OrderStatus
├── exception/       # Custom ApiException hierarchy & GlobalExceptionHandler
├── mapper/          # DtoMapper (Entity <-> DTO conversion)
├── repository/      # Spring Data JPA repositories
├── security/        # JwtTokenService, JwtAuthenticationFilter, AuthenticatedUser, SecurityUtils
└── service/
    └── impl/        # Transactional business logic implementations
```

---

## MySQL 8.0 Setup

1. Ensure **MySQL 8.0** is installed and running on `localhost:3306` (or configure `DB_HOST` / `DB_PORT`).
2. The JDBC URL in `src/main/resources/application.yml` includes `createDatabaseIfNotExist=true` for `product_management_db`, or you can pre-create the database manually:

```sql
CREATE DATABASE IF NOT EXISTS product_management_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

3. Flyway automatically executes `V1__init_schema.sql` and `V2__seed_roles.sql` on application startup (`spring.jpa.hibernate.ddl-auto: none`).

---

## Configuration & Startup

Environment variables supported by `src/main/resources/application.yml`:

| Variable | Default | Description |
| :--- | :--- | :--- |
| `DB_HOST` | `localhost` | MySQL host |
| `DB_PORT` | `3306` | MySQL port |
| `DB_NAME` | `product_management_db` | MySQL database name |
| `DB_USERNAME` | `root` | MySQL username |
| `DB_PASSWORD` | *(empty)* | MySQL password |
| `SERVER_PORT` | `8080` | HTTP server port |
| `JWT_SECRET` | `dev-only-jwt-secret-...` | HMAC-SHA256 signing key (minimum 32 bytes; override outside local dev) |
| `JWT_EXPIRATION_MS` | `86400000` | Token lifetime in milliseconds (default 24h) |
| `BOOTSTRAP_SUPER_ADMIN_ENABLED` | `false` | Set `true` to create the initial `SUPER_ADMIN` user if none exists |
| `BOOTSTRAP_SUPER_ADMIN_EMAIL` | *(empty)* | Email for bootstrapped `SUPER_ADMIN` |
| `BOOTSTRAP_SUPER_ADMIN_PASSWORD` | *(empty)* | Password for bootstrapped `SUPER_ADMIN` (min 8 chars) |
| `BOOTSTRAP_SUPER_ADMIN_NAME` | `System Super Admin` | Full name for bootstrapped `SUPER_ADMIN` |

### Run with Maven (PowerShell)

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your-mysql-password"
$env:JWT_SECRET="replace-with-a-strong-32-plus-byte-secret-key"
$env:BOOTSTRAP_SUPER_ADMIN_ENABLED="true"
$env:BOOTSTRAP_SUPER_ADMIN_EMAIL="superadmin@example.com"
$env:BOOTSTRAP_SUPER_ADMIN_PASSWORD="ChangeMe123!"

mvn spring-boot:run
```

---

## Database Schema

Schema is managed by Flyway (`src/main/resources/db/migration/V1__init_schema.sql`):

| Table | Purpose | Key Constraints |
| :--- | :--- | :--- |
| `roles` | Role definitions (`USER`, `ADMIN`, `SUPER_ADMIN`) | `UNIQUE (name)` |
| `users` | Registered accounts and BCrypt password hashes | `UNIQUE (email)`, `FK -> roles(id)` |
| `categories` | Product categories | `UNIQUE (name)` |
| `products` | Product catalog items (`price DECIMAL(12,2)`, `enabled`) | `UNIQUE (sku)`, `FK -> categories(id)`, `CHECK (price >= 0)` |
| `inventory` | Authoritative stock count per product (`version` for optimistic locking) | `UNIQUE (product_id)`, `FK -> products(id)`, `CHECK (available_quantity >= 0)` |
| `cart` | One shopping cart per user | `UNIQUE (user_id)`, `FK -> users(id)` |
| `cart_items` | Line items inside a cart | `UNIQUE (cart_id, product_id)`, `CHECK (quantity > 0)` |
| `addresses` | User delivery addresses | `FK -> users(id)` |
| `orders` | Order headers with shipping address snapshot and `total_amount` | `UNIQUE (order_number)`, `FK -> users(id)` |
| `order_items` | Order line items with SKU, name, and unit price snapshots | `FK -> orders(id)`, `FK -> products(id)`, `CHECK (quantity > 0)` |

**Design choices:**
- Each user has a single `Role` (`users.role_id`).
- Each product belongs to one `Category` (`products.category_id`).
- Inventory is stored in one authoritative table (`inventory.available_quantity`) with a `1:1` relationship to `products`.

---

## Authentication & Super Admin Bootstrap

- Public registration (`POST /api/auth/register`) always assigns the `USER` role.
- Passwords are hashed using `BCryptPasswordEncoder` and password hashes are never returned in responses.
- Protected endpoints require an `Authorization: Bearer <accessToken>` header.
- Ownership-sensitive endpoints (`/api/cart`, `/api/addresses`, `/api/orders`) derive the acting user from the authenticated JWT principal (`SecurityUtils`), preventing IDOR access to other users' resources.
- Disabled accounts (`enabled = false`) are rejected both on login (`403 ACCOUNT_DISABLED`) and on subsequent JWT-authenticated requests (`401 UNAUTHORIZED`).
- To create the first `SUPER_ADMIN`, set `BOOTSTRAP_SUPER_ADMIN_ENABLED=true` along with email and password environment variables on first startup.

---

## Inventory Validation & Concurrency Strategy

Checkout (`OrderServiceImpl.checkout`) executes inside a single `@Transactional` boundary:

1. Verifies the authenticated user and validates that the chosen delivery `addressId` belongs to that user.
2. Loads the user's cart and rejects an empty cart (`400 EMPTY_CART`).
3. Collects distinct `productId` values sorted in ascending order and acquires **`PESSIMISTIC_WRITE`** (`SELECT ... FOR UPDATE`) row locks on `inventory` joined with `products` (`InventoryRepository.findAllByProductIdInOrderByProductIdAscForUpdate`).
   - Deterministic ascending lock ordering prevents deadlocks when concurrent transactions check out overlapping sets of products.
   - Loading `Product` and `Inventory` inside the locking query (rather than pre-fetching them earlier in the transaction) guarantees Hibernate and MySQL InnoDB read the latest committed stock, product status, and prices.
4. Validates every item before modifying any state:
   - Rejects disabled products (`400 PRODUCT_UNAVAILABLE`).
   - Rejects zero/negative quantities (`400 INVALID_OPERATION`).
   - Rejects insufficient stock (`400 INSUFFICIENT_INVENTORY`).
5. Computes line totals and order total using server-side `BigDecimal` prices.
6. Decrements inventory, persists the `Order` (`PLACED`) with `OrderItem` snapshots and shipping address snapshot, and clears the user's cart.
7. If any validation step fails, the transaction rolls back completely—no inventory is modified and no order is created.

---

## API Endpoints

### Authentication (`/api/auth`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Register a new `USER` account |
| `POST` | `/api/auth/login` | Public | Authenticate and receive JWT |
| `GET` | `/api/auth/me` | Authenticated | Get current user profile |

### Catalog (`/api`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/categories` | Authenticated | List all categories |
| `GET` | `/api/categories/{id}` | Authenticated | Get category details |
| `GET` | `/api/products` | Authenticated | List enabled products (optional `?categoryId=`, pageable) |
| `GET` | `/api/products/{id}` | Authenticated | Get enabled product details |

### Cart (`/api/cart`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/cart` | Authenticated | Get current user's cart |
| `POST` | `/api/cart/items` | Authenticated | Add product to cart (or increment quantity) |
| `PUT` | `/api/cart/items/{itemId}` | Authenticated | Update cart item quantity |
| `DELETE` | `/api/cart/items/{itemId}` | Authenticated | Remove an item from cart |
| `DELETE` | `/api/cart` | Authenticated | Clear current user's cart |

### Addresses (`/api/addresses`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/addresses` | Authenticated | List current user's addresses |
| `GET` | `/api/addresses/{addressId}` | Authenticated | Get owned address details |
| `POST` | `/api/addresses` | Authenticated | Create a delivery address |
| `PUT` | `/api/addresses/{addressId}` | Authenticated | Update an owned address |
| `DELETE` | `/api/addresses/{addressId}` | Authenticated | Delete an owned address |

### Orders (`/api/orders`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/orders/checkout` | Authenticated | Validate cart/stock and place an order |
| `GET` | `/api/orders` | Authenticated | List current user's order history (pageable) |
| `GET` | `/api/orders/{orderId}` | Authenticated | Get owned order details |

### Admin Products & Inventory (`/api/admin`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/admin/products` | `ADMIN`, `SUPER_ADMIN` | List all products (enabled & disabled, optional `?categoryId=`) |
| `GET` | `/api/admin/products/{productId}` | `ADMIN`, `SUPER_ADMIN` | Get product details (including disabled) |
| `POST` | `/api/admin/products` | `ADMIN`, `SUPER_ADMIN` | Create product with initial inventory |
| `PUT` | `/api/admin/products/{productId}` | `ADMIN`, `SUPER_ADMIN` | Update product details |
| `PATCH` | `/api/admin/products/{productId}/price` | `ADMIN`, `SUPER_ADMIN` | Update product price |
| `PATCH` | `/api/admin/products/{productId}/status` | `ADMIN`, `SUPER_ADMIN` | Enable or disable product |
| `PATCH` | `/api/admin/products/{productId}/category` | `ADMIN`, `SUPER_ADMIN` | Assign product category |
| `GET` | `/api/admin/inventory/{productId}` | `ADMIN`, `SUPER_ADMIN` | View product inventory |
| `PUT` | `/api/admin/inventory/{productId}` | `ADMIN`, `SUPER_ADMIN` | Update product inventory (`>= 0`) |

### Super Admin Management (`/api/super-admin`)
| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/super-admin/users` | `SUPER_ADMIN` | List all users (pageable) |
| `GET` | `/api/super-admin/users/{userId}` | `SUPER_ADMIN` | Get user details |
| `PUT` | `/api/super-admin/users/{userId}` | `SUPER_ADMIN` | Update user name and enabled flag |
| `PUT` | `/api/super-admin/users/{userId}/role` | `SUPER_ADMIN` | Assign role (`USER`, `ADMIN`, `SUPER_ADMIN`) |
| `GET` | `/api/super-admin/categories` | `SUPER_ADMIN` | List categories |
| `GET` | `/api/super-admin/categories/{categoryId}` | `SUPER_ADMIN` | Get category details |
| `POST` | `/api/super-admin/categories` | `SUPER_ADMIN` | Create category |
| `PUT` | `/api/super-admin/categories/{categoryId}` | `SUPER_ADMIN` | Update category |
| `DELETE` | `/api/super-admin/categories/{categoryId}` | `SUPER_ADMIN` | Delete category (409 if products reference it) |
| `GET` | `/api/super-admin/orders` | `SUPER_ADMIN` | List all orders (optional `?status=PLACED\|CANCELLED`, pageable) |
| `GET` | `/api/super-admin/orders/{orderId}` | `SUPER_ADMIN` | View any order details |

---

## Sample API Requests

A ready-to-import Postman collection is included at `postman/Product-Order-System.postman_collection.json`. You can also test the endpoints using `curl` as shown below:

### 1. Register & Login
```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Alice Buyer",
    "email": "alice@example.com",
    "password": "Password123!"
  }'
```

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "superadmin@example.com",
    "password": "ChangeMe123!"
  }'
```

### 2. Create Category (`SUPER_ADMIN`)
```bash
curl -X POST http://localhost:8080/api/super-admin/categories \
  -H "Authorization: Bearer <SUPER_ADMIN_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Electronics",
    "description": "Computers and accessories"
  }'
```

### 3. Create Product & Update Inventory (`ADMIN` or `SUPER_ADMIN`)
```bash
curl -X POST http://localhost:8080/api/admin/products \
  -H "Authorization: Bearer <ADMIN_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "sku": "KB-MECH-01",
    "name": "Mechanical Keyboard",
    "description": "Tactile wireless mechanical keyboard",
    "price": 129.99,
    "categoryId": 1,
    "initialQuantity": 25,
    "enabled": true
  }'
```

```bash
curl -X PUT http://localhost:8080/api/admin/inventory/1 \
  -H "Authorization: Bearer <ADMIN_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "availableQuantity": 30
  }'
```

### 4. Add Delivery Address, Add Cart Item & Checkout (`USER`)
```bash
curl -X POST http://localhost:8080/api/addresses \
  -H "Authorization: Bearer <USER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "fullName": "Alice Buyer",
    "phone": "555-0199",
    "line1": "100 Main Street",
    "city": "Austin",
    "state": "TX",
    "postalCode": "78701",
    "country": "USA",
    "defaultAddress": true
  }'
```

```bash
curl -X POST http://localhost:8080/api/cart/items \
  -H "Authorization: Bearer <USER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "productId": 1,
    "quantity": 2
  }'
```

```bash
curl -X POST http://localhost:8080/api/orders/checkout \
  -H "Authorization: Bearer <USER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "addressId": 1
  }'
```

---

## Running Tests

Automated tests run against an in-memory H2 database configured in MySQL compatibility mode (`src/test/resources/application-test.yml`) with Flyway migrations enabled:

```bash
mvn test
```

---

## Known Limitations

- **Simulated Payment:** Checkout validates cart contents, product availability, ownership of the delivery address, and inventory stock, then places the order directly (`OrderStatus.PLACED`). No external payment gateway is integrated.
- **Order Cancellation / Refunds:** `OrderStatus` defines `PLACED` and `CANCELLED`, while the implemented workflow focuses on checkout placement and order retrieval; an order cancellation/restock endpoint is not included.
- **Single Role & Single Category Model:** Each user holds one role and each product belongs to one category.
