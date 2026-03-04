# Retail Order Processing Pipeline

A Retail async order pipeline using Java Spring Boot + Apache Kafka implementing the **Saga pattern**.

---

## Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Client (curl / Postman)                       │
└────────────────────────────┬────────────────────────────────────────┘
                             │ POST /api/orders
                             ▼
┌────────────────────────────────────────────────────────────────────┐
│                    ORDER SERVICE  (port 8081)                       │
│  - Saves order to H2 (status=PLACED)                               │
│  - Publishes OrderPlacedEvent → [order.placed]                     │
│  - Consumes [order.confirmed] / [order.failed] → updates H2 status │
└───────────────────────────┬────────────────────────────────────────┘
                            │  order.placed
                            ▼
┌────────────────────────────────────────────────────────────────────┐
│                  INVENTORY SERVICE  (port 8082)                     │
│  - Consumes [order.placed]                                         │
│  - Idempotency: skips duplicate orderIds                           │
│  - Checks PostgreSQL inventory table                               │
│     All in stock → decrement qty, publish → [order.confirmed]    │
│     Any OOS     → no deduction (Saga rollback),                  │
│                     publish → [order.failed]                        │
│  - DLT: order.placed.DLT for poison-pill messages                  │
└───────┬───────────────────────────────────────┬────────────────────┘
        │ order.confirmed                        │ order.failed
        ▼                                        ▼
┌────────────────────────────────────────────────────────────────────┐
│                 NOTIFICATION SERVICE  (port 8083)                   │
│  - Consumes both [order.confirmed] and [order.failed]              │
│  - Logs customer-facing notification messages                      │
└────────────────────────────────────────────────────────────────────┘

Infrastructure (Docker):
  Zookeeper :2181 | Kafka :9092 | PostgreSQL :5432 | Kafka-UI :8080
```

---

## Kafka Topics

| Topic              | Producer           | Consumer(s)                              |
|--------------------|--------------------|------------------------------------------|
| `order.placed`     | Order Service      | Inventory Service                        |
| `order.confirmed`  | Inventory Service  | Order Service, Notification Service      |
| `order.failed`     | Inventory Service  | Order Service, Notification Service      |
| `order.placed.DLT` | Spring Kafka DLT   | (manual inspection via Kafka UI)         |

---

## How to Run

### 1. Start infrastructure

```bash
docker-compose up -d
```

Wait ~30 seconds for Kafka and PostgreSQL to be ready.

### 2. Start each service (in separate terminals)

```bash
# Terminal 1
cd order-service
mvn spring-boot:run

# Terminal 2
cd inventory-service
mvn spring-boot:run

# Terminal 3
cd notification-service
mvn spring-boot:run
```

---

## Test Scenarios

### Scenario 1: Happy Path — Nike Shoes (in stock, qty=20)

```bash
curl -s -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-001",
    "items": [
      { "productId": "PROD003", "productName": "Nike Shoes", "quantity": 2 }
    ]
  }' | jq .
```

Expected flow:
- Order Service → returns `{ "status": "PLACED", ... }`
- Inventory Service → reserves 2 Nike Shoes, publishes `order.confirmed`
- Notification Service logs: ` ORDER CONFIRMED | ...`
- Order Service updates status to `CONFIRMED`

Check order status:
```bash
curl http://localhost:8081/api/orders/{orderId} | jq .
```

---

### Scenario 2: Out of Stock — Samsung TV (qty=0)

```bash
curl -s -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-002",
    "items": [
      { "productId": "PROD002", "productName": "Samsung TV", "quantity": 1 }
    ]
  }' | jq .
```

Expected flow:
- Inventory Service → Samsung TV qty=0, publishes `order.failed`
- Notification Service logs: ` ORDER FAILED | ... A full refund will be processed...`
- Order Service updates status to `FAILED`

---

### Scenario 3: Mixed Order — One Item Out of Stock

```bash
curl -s -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "CUST-003",
    "items": [
      { "productId": "PROD001", "productName": "iPhone 15", "quantity": 1 },
      { "productId": "PROD002", "productName": "Samsung TV", "quantity": 1 }
    ]
  }' | jq .
```

Expected flow:
- Inventory Service detects Samsung TV OOS — **no inventory is decremented** (Saga compensating action)
- Publishes `order.failed` with `failedItems: ["PROD002"]`
- iPhone 15 quantity remains unchanged

---

## Kafka UI

Open [http://localhost:8080](http://localhost:8080) in your browser.

- **Topics** → select `order.placed`, `order.confirmed`, `order.failed`, or `order.placed.DLT`
- Click **Messages** to inspect event payloads in real time
- Use **Consumer Groups** to monitor lag for each service group

---

## Seed Data (PostgreSQL)

The inventory-service seeds these products on startup via `data.sql`:

| Product ID | Name           | Stock |
|------------|----------------|-------|
| PROD001    | iPhone 15      | 5     |
| PROD002    | Samsung TV     | 0   |
| PROD003    | Nike Shoes     | 20    |
| PROD004    | PlayStation 5  | 2     |

---

## Key Design Decisions

| Concept              | Implementation                                                  |
|----------------------|-----------------------------------------------------------------|
| Saga Pattern         | Inventory checks ALL items before ANY deduction; publishes compensating failure event if OOS |
| Idempotency          | `ConcurrentHashMap` set in Inventory Service guards duplicate Kafka redeliveries |
| Dead Letter Topic    | `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` → `order.placed.DLT` |
| Async Fire-and-Forget| Order Service returns `PLACED` immediately; status updated via separate Kafka consumer |
| No Service Discovery | Services communicate exclusively through Kafka topics           |
