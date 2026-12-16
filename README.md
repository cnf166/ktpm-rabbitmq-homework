# Course Registration Notification System

Event-driven course registration system built with **Java 21**, **Spring Boot 4**, **Spring AMQP**, and **RabbitMQ**.

A single registration event published by `registration-service` is broadcast through a durable **Fanout Exchange** to three independent consumers (`email-service`, `tuition-service`, and `timetable-service`), each with its own durable queue, isolated H2 database, `notificationId` idempotency store, manual ACK handling, bounded retries, and Dead Letter Queue (DLQ).

## Tech Stack

- **Runtime & Framework:** Java 21, Spring Boot 4.0.10, Spring AMQP 4, Spring Data JPA
- **Broker & Storage:** RabbitMQ 4.0 (`rabbitmq:4.0-management-alpine`), isolated file-backed H2 per service
- **Build & Infra:** Maven, Docker Compose
- **Testing:** JUnit 5, Mockito, Spring Boot Test (`@WebMvcTest`, `@DataJpaTest`), Testcontainers

## Architecture

```text
Client ──(HTTP)──▶ registration-service (:8081) ──▶ [registration-db]
                           │
             persistent JSON event (Publisher Confirms)
                           ▼
             [registration.events.exchange (FANOUT)]
              ┌────────────┼────────────┐
              ▼            ▼            ▼
      email.registration  tuition.reg.  timetable.reg.
           .queue           .queue         .queue
         (DLX → dlq)      (DLX → dlq)    (DLX → dlq)
              │            │            │
              ▼            ▼            ▼
       email-service  tuition-service  timetable-service
              │            │            │
         [email-db]    [tuition-db]   [timetable-db]
```

More details: [docs/architecture.md](docs/architecture.md) · [docs/rabbitmq-topology.md](docs/rabbitmq-topology.md)

## RabbitMQ Configuration

| Resource | Type | Durable | Binding / DLQ |
| :--- | :--- | :---: | :--- |
| `registration.events.exchange` | `fanout` | Yes | Broadcasts every registration event |
| `registration.dlx` | `direct` | Yes | Routes rejected messages to per-service DLQs |
| `email.registration.queue` | Queue | Yes | Bound to `registration.events.exchange` → DLQ `email.registration.dlq` |
| `tuition.registration.queue` | Queue | Yes | Bound to `registration.events.exchange` → DLQ `tuition.registration.dlq` |
| `timetable.registration.queue` | Queue | Yes | Bound to `registration.events.exchange` → DLQ `timetable.registration.dlq` |
| `*.registration.dlq` (×3) | DLQ | Yes | Bound to `registration.dlx` by queue name |

## Quick Start

### 1. Start RabbitMQ

```bash
cp .env.example .env   # optional: customize credentials/ports
docker compose up -d
```

Management UI: http://localhost:15672 (default: `rabbitmq` / `rabbitmq`).

### 2. Run Each Service (Java 21, 4 Terminals)

```bash
# Terminal 1 — Producer (port 8081)
cd registration-service && mvn spring-boot:run

# Terminal 2 — Email consumer
cd email-service && mvn spring-boot:run

# Terminal 3 — Tuition consumer (configurable rate per credit)
cd tuition-service && TUITION_PRICE_PER_CREDIT=500000 mvn spring-boot:run

# Terminal 4 — Timetable consumer
cd timetable-service && mvn spring-boot:run
```

> All services read `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD` from the environment (matching `.env.example`).

## REST API (`http://localhost:8081`)

### `POST /api/registrations`

```bash
curl -X POST http://localhost:8081/api/registrations \
  -H "Content-Type: application/json" \
  -d '{"studentId":"SV001","courseId":"INT3306","credits":3}'
```

Returns `201 Created` with `id`, `notificationId`, `studentId`, `courseId`, `credits`, and `registeredAt` (`400` on invalid input, `409` on duplicate student/course registration).

### `GET /api/registrations`

```bash
curl http://localhost:8081/api/registrations
curl "http://localhost:8081/api/registrations?studentId=SV001"
```

## Expected Console Outputs

```text
[EMAIL] Đã gửi email cho SV001
Course: INT3306
Credits: 3
Notification ID: 550e8400-e29b-41d4-a716-446655440000
```

```text
[TUITION] Student: SV001
Course: INT3306
Credits: 3
Price per credit: 500000 VND
Total: 1500000 VND
Cumulative student tuition: 1500000 VND
```

```text
[TIMETABLE] Student: SV001
Registered courses:
- INT3306 (3 credits)
- INT3401 (3 credits)
```

## Demonstration Scenarios

Complete copy-paste commands for all 5 presentation scenarios are in [docs/demonstration-guide.md](docs/demonstration-guide.md):

1. **Normal registration:** Register one course and verify all 3 consumers receive the same event.
2. **Multiple registrations:** Register 5 courses and verify total tuition and timetable entries.
3. **Stop one consumer:** Stop `tuition-service`, register 5 courses, verify Email & Timetable keep working, then restart `tuition-service` to drain the 5 queued messages.
4. **Add a new consumer (`Student Statistics Service`):** Bind `statistics.registration.queue` to `registration.events.exchange` with zero changes to `registration-service`.
5. **Duplicate delivery:** Republish the same `notificationId` twice and verify every consumer skips duplicate business side effects.

## Core Messaging Concepts

| Concept | Summary |
| :--- | :--- |
| **Producer vs Consumer** | Producers publish events to exchanges (`registration-service`); consumers subscribe to queues and handle events independently (`email`, `tuition`, `timetable`). |
| **Exchange vs Queue** | Exchanges route incoming messages based on bindings; queues durably buffer messages until consumers acknowledge them. |
| **Fanout Exchange** | Broadcasts every message to every bound queue regardless of routing key — ideal when all downstream services need every registration event. |
| **Competing Consumers** | Multiple consumers on one shared queue split messages round-robin (good for scaling replicas of one service, wrong for broadcasting across different services). |
| **Message Acknowledgment** | Manual `basicAck` deletes a message only after local processing succeeds; `basicNack(requeue=false)` routes unrecoverable failures to the DLQ. |
| **Durable Queue & Persistent Message** | Durable queues survive broker restarts; `PERSISTENT` delivery writes messages to disk. Both are required to prevent message loss across restarts. |
| **Retry & Dead Letter Queue (DLQ)** | Transient failures are retried with bounded backoff; exhausted retries or malformed payloads move to `*.registration.dlq` via `registration.dlx` instead of being dropped or looping forever. |
| **Idempotency** | RabbitMQ guarantees *at-least-once* delivery, not exactly-once business processing. Each consumer persists processed `notificationId`s in its own database inside the same transaction as its business update. In-memory sets are avoided because they lose state on restart and cannot scale across instances. |
| **Consumer Independence** | Separate queues and isolated databases mean downtime in one consumer never blocks the producer or sibling consumers. |
| **Zero-Change Extensibility** | Because the producer only knows the exchange name, adding a new consumer (like `Student Statistics Service`) only requires binding a new queue — no producer changes needed. |

## Running Tests

```bash
for svc in registration-service email-service tuition-service timetable-service; do
  (cd "$svc" && mvn clean verify)
done
```

Testcontainers integration tests (`*IntegrationTest`) run automatically when Docker is accessible and skip cleanly when Docker is unavailable.

## Known Limitations

- **Producer dual-write:** DB save and RabbitMQ publish are sequential rather than using a Transactional Outbox pattern.
- **File-backed H2:** Keeps setup lightweight (only RabbitMQ in Docker) while surviving restarts; multi-instance consumer scaling would require a shared RDBMS (e.g., PostgreSQL).
- **In-listener retries:** Simple bounded backoff on the consumer thread; high-throughput production systems typically use TTL retry queues.
- **Manual DLQ replay & simulated email:** DLQ messages are inspected/replayed via the Management UI, and emails print to stdout per assignment scope.
