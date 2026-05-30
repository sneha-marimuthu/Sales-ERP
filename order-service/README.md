# Order Service

Spring Boot microservice for order creation, order items, inventory validation, stock reservation, cancellation, and order lifecycle management.

## Run

```powershell
cd order-service
mvn spring-boot:run
```

Default port: `8083`

Environment variables:

```text
DB_URL=jdbc:postgresql://localhost:5432/sales_erp
DB_USERNAME=postgres
DB_PASSWORD=postgres
JWT_SECRET=bXlfc3VwZXJfc2VjcmV0X2tleV90aGF0X2lzX2F0X2xlYXN0XzMyX2J5dGVzX2xvbmc=
PRODUCT_SERVICE_URL=http://localhost:8081
INVENTORY_SERVICE_URL=http://localhost:8082
DEFAULT_WAREHOUSE=MAIN
SERVER_PORT=8083
```

## Endpoints

```text
POST   /orders
GET    /orders
GET    /orders/{id}
GET    /orders/user/{userId}
PUT    /orders/{id}/status
PUT    /orders/{id}/cancel
GET    /orders/{id}/history
DELETE /orders/{id}
```

All endpoints require `Authorization: Bearer <jwt>`.

Order creator assignment is resolved from the authenticated JWT subject email. The service looks up that email in the auth `users` table and stores the real `users.id` on the order. Any `userId` in the create-order payload is ignored for ownership and kept only for backward-compatible clients.

## Create Order Payload

```json
{
  "userId": 7,
  "items": [
    {
      "productId": 101,
      "quantity": 2,
      "warehouse": "MAIN"
    },
    {
      "productId": 102,
      "quantity": 1
    }
  ]
}
```

## Status Update Payload

```json
{
  "status": "CONFIRMED"
}
```

Allowed lifecycle:

```text
PENDING -> CONFIRMED
CONFIRMED -> PROCESSING
PROCESSING -> SHIPPED
SHIPPED -> DELIVERED

PENDING -> CANCELLED
CONFIRMED -> CANCELLED

DELIVERED -> terminal
CANCELLED -> terminal
```

Cancellation restores inventory through inventory-service using reference `ORDER-CANCEL-{orderId}`.

## Tests

```powershell
mvn test
```
