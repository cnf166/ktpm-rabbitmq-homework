# RabbitMQ Messaging Topology

## 1. Topology Diagram

```text
                       [registration.events.exchange]
                         type: fanout, durable: true
                    /                 |                  \
                   v                  v                   v
  +--------------------------+ +--------------------------+ +----------------------------+
  | email.registration.queue | |tuition.registration.queue| |timetable.registration.queue|
  | durable: true            | | durable: true            | | durable: true              |
  | x-dead-letter-exchange:  | | x-dead-letter-exchange:  | | x-dead-letter-exchange:    |
  |   registration.dlx       | |   registration.dlx       | |   registration.dlx         |
  | x-dead-letter-routing-key| | x-dead-letter-routing-key| | x-dead-letter-routing-key: |
  |   email.registration.dlq | |   tuition.registration.dlq| |   timetable.registration.dlq|
  +------------+-------------+ +------------+-------------+ +-------------+--------------+
               |                            |                             |
               |  on exhausted retries or invalid payload:                |
               |       channel.basicNack(deliveryTag, false, false)       |
               v                            v                             v
                                  [registration.dlx]
                              type: direct, durable: true
                    /                 |                  \
    rk: email.     v    rk: tuition.  v    rk: timetable. v
    registration.dlq    registration.dlq   registration.dlq
  +------------------------+ +--------------------------+ +----------------------------+
  | email.registration.dlq | | tuition.registration.dlq | | timetable.registration.dlq |
  | durable: true          | | durable: true            | | durable: true              |
  +------------------------+ +--------------------------+ +----------------------------+
```

---

## 2. Why This Topology Is Necessary

### Why a Fanout Exchange Instead of Direct/Topic?
Every downstream service (Email, Tuition, Timetable — and any future subscriber like Student Statistics) must receive **every** course registration event regardless of student or course ID. A `fanout` exchange unconditionally broadcasts every message to all bound queues without routing-key filtering overhead.

### Why Three Separate Queues Instead of One Shared Queue?
If all three services consumed from a single queue, RabbitMQ would apply the **Competing Consumers** pattern:
- Event 1 would go *only* to Email Service.
- Event 2 would go *only* to Tuition Service.
- Event 3 would go *only* to Timetable Service.

Each service would miss 2/3 of registrations. Separate queues guarantee:
1. **Broadcast semantics:** Every consumer receives 100% of events.
2. **Independent availability:** Stopping `tuition-service` causes messages to buffer in `tuition.registration.queue` without blocking or affecting `email.registration.queue` or `timetable.registration.queue`.
3. **Independent scaling:** If Email Service later needs 3 replicas, those 3 replicas can compete on `email.registration.queue` without affecting Tuition or Timetable queues.

### Why Each Consumer Declares Its Own Queue (Not the Producer)
The producer (`registration-service`) declares **only** `registration.events.exchange`. Each consumer declares its own queue, binding, and DLQ. This ensures adding a new consumer (Scenario 4) requires **zero code changes** and **zero redeployments** of `registration-service`.

---

## 3. Message Lifecycle & Failure Handling

1. **Publish:** `RegistrationEventPublisher` sends JSON with `deliveryMode = PERSISTENT`, `messageId = notificationId`, and awaits a broker Publisher Confirm (`spring.rabbitmq.publisher-confirm-type: correlated`).
2. **Deliver:** RabbitMQ routes a copy of the persistent message to each bound durable queue and delivers it to connected consumers (`prefetchCount = 10`).
3. **Process (Manual ACK):**
   - **Valid new event:** Processed transactionally -> `channel.basicAck(deliveryTag, false)`.
   - **Duplicate `notificationId`:** Skipped without repeating side effects -> `channel.basicAck(deliveryTag, false)`.
   - **Transient `RuntimeException`:** Retried up to `max-attempts` (default `3`) with linear backoff (`500ms * attempt`). If recovered -> `basicAck`. If all attempts fail -> `channel.basicNack(deliveryTag, false, false)`.
   - **Invalid payload (`IllegalArgumentException`) or malformed JSON (`MessageConversionException`):** Immediately rejected with `requeue=false` (`defaultRequeueRejected = false`), preventing poison-pill infinite loops.
4. **Dead Lettering:** Any message rejected with `requeue=false` is automatically routed by RabbitMQ to `registration.dlx` using the queue's configured `x-dead-letter-routing-key`, landing safely in that service's `*.registration.dlq` for inspection and manual replay.
