# System Architecture

## 1. High-Level Overview

The Course Registration Notification System follows an **event-driven publish-subscribe architecture** built on RabbitMQ. It consists of four independently deployable Spring Boot 4 applications that communicate exclusively via asynchronous JSON events.

```text
+-------------------+          REST (HTTP)          +------------------------+
|  Student / Client | ----------------------------> |  registration-service  |
+-------------------+                               |     (Producer :8081)   |
                                                    +-----------+------------+
                                                                |
                                            H2 file DB          | AMQP Publish (Persistent)
                                        (registration-db)       v
                                                    +------------------------+
                                                    | registration.events    |
                                                    | .exchange (FANOUT)     |
                                                    +--+--------+---------+--+
                                                       |        |         |
                                         +-------------+        |         +--------------+
                                         v                      v                        v
                          +--------------------+  +--------------------+  +------------------------+
                          | email.registration |  | tuition.registration|  | timetable.registration |
                          |      .queue        |  |       .queue       |  |         .queue         |
                          +---------+----------+  +---------+----------+  +-----------+------------+
                                    |                       |                         |
                                    v                       v                         v
                          +------------------+    +------------------+    +----------------------+
                          |  email-service   |    | tuition-service  |    |  timetable-service   |
                          +--------+---------+    +--------+---------+    +-----------+----------+
                                   |                       |                          |
                                   v                       v                          v
                            [email-db (H2)]        [tuition-db (H2)]         [timetable-db (H2)]
```

---

## 2. Service Responsibilities & Data Ownership

Each service is a self-contained Maven project with **no shared entities, no shared database, and no direct HTTP/RPC calls between services**:

| Service | Role | Own Storage | Responsibilities |
| :--- | :--- | :--- | :--- |
| `registration-service` | Producer + REST API (`:8081`) | `./data/registration-db` (`course_registrations`) | Validate & store registrations, reject duplicate `(studentId, courseId)`, generate `notificationId`, publish persistent `CourseRegistrationEvent` with Publisher Confirms |
| `email-service` | Consumer | `./data/email-db` (`processed_notifications`) | Deduplicate by `notificationId`, print simulated email notification |
| `tuition-service` | Consumer | `./data/tuition-db` (`processed_notifications`, `tuition_records`) | Deduplicate by `notificationId`, compute `credits * pricePerCredit`, persist tuition record, print course & cumulative tuition |
| `timetable-service` | Consumer | `./data/timetable-db` (`processed_notifications`, `timetable_entries`) | Deduplicate by `notificationId`, maintain independent student course list, print updated timetable |

---

## 3. Event Contract & Decoupling

### Event Schema (JSON)
```json
{
  "notificationId": "550e8400-e29b-41d4-a716-446655440000",
  "studentId": "SV001",
  "courseId": "INT3306",
  "credits": 3
}
```

### Avoiding Java Class Coupling (`__TypeId__`)
Each service defines its own `CourseRegistrationEvent` Java record inside its own package (`com.university.<service>.dto.CourseRegistrationEvent`). Every service configures Spring AMQP 4's `JacksonJsonMessageConverter` with `TypePrecedence.INFERRED`, which instructs consumers to deserialize incoming JSON into their own `@RabbitListener` method parameter type rather than relying on the producer's `__TypeId__` header. This ensures:
- Zero shared bytecode dependencies between services.
- New consumers (e.g., `Student Statistics Service`, even in Python/Node.js) can consume the same event without Java type headers.
- Raw JSON messages published from the RabbitMQ Management UI (Scenario 5) deserialize cleanly.

---

## 4. Reliability & Idempotency Design

### Delivery Guarantee vs. Business Processing Guarantee
- **RabbitMQ guarantee:** *At-least-once delivery* (via durable queues + persistent messages + publisher confirms + manual `basicAck`). A message may be delivered more than once if a network drop or consumer crash occurs after processing but before the broker receives `basicAck`.
- **Consumer business guarantee:** *Idempotent processing* via the `notificationId` key.

### Atomic Local Transaction
Inside each consumer service:
1. Validate required event fields (`notificationId`, `studentId`, `courseId`, `credits > 0`).
2. Check `processed_notifications` by primary key `notification_id`.
3. Insert `ProcessedNotification` (`saveAndFlush`) and perform the domain write (`TuitionRecord` or `TimetableEntry`) inside a single `@Transactional` method.
4. Only after the transaction commits does the listener send `channel.basicAck(deliveryTag, false)`.

If the same `notificationId` arrives again (broker redelivery or manual duplicate publish), the consumer detects the existing primary key, skips business side effects, and ACKs the message cleanly.

### Why Persistent Deduplication Instead of In-Memory?
An in-memory `Set<String>` fails whenever a service restarts (such as in Scenario 3), loses memory under crashes, cannot scale across multiple instances, and leaks memory over time. Persisting `processed_notifications` in each consumer's local database ensures deduplication survives service restarts.
