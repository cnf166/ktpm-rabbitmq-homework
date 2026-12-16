# Demonstration Guide

This guide provides reproducible, step-by-step instructions for demonstrating all 5 assignment scenarios live during a university presentation.

---

## Prerequisites

1. **Start RabbitMQ:**
   ```bash
   docker compose up -d
   ```
2. **Open RabbitMQ Management UI:** http://localhost:15672 (login: `rabbitmq` / `rabbitmq`).
   - Keep the **Exchanges** and **Queues and Streams** tabs open to visualize routing and message accumulation live.
3. **Clean local H2 data (optional, for a fresh demo):**
   ```bash
   rm -rf registration-service/data email-service/data tuition-service/data timetable-service/data
   ```
4. **Ensure Java 21 is active** in each terminal (if needed: `export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 && export PATH="$JAVA_HOME/bin:$PATH"`).

---

## Start All Four Services (4 Separate Terminals)

```bash
# Terminal 1 — Registration Service (:8081)
cd registration-service && mvn spring-boot:run

# Terminal 2 — Email Service
cd email-service && mvn spring-boot:run

# Terminal 3 — Tuition Service (500,000 VND / credit)
cd tuition-service && TUITION_PRICE_PER_CREDIT=500000 mvn spring-boot:run

# Terminal 4 — Timetable Service
cd timetable-service && mvn spring-boot:run
```

Verify in RabbitMQ Management UI -> **Exchanges** -> `registration.events.exchange` that all three durable queues (`email.registration.queue`, `tuition.registration.queue`, `timetable.registration.queue`) are bound.

---

## Scenario 1: Normal Registration

Register one course (`INT3306`, 3 credits) for `SV001`:

```bash
curl -s -X POST http://localhost:8081/api/registrations \
  -H "Content-Type: application/json" \
  -d '{"studentId":"SV001","courseId":"INT3306","credits":3}' | jq .
```

### Expected Verification
- **HTTP response:** `201 Created` containing a generated `notificationId`.
- **Terminal 2 (Email):**
  ```text
  [EMAIL] Đã gửi email cho SV001
  Course: INT3306
  Credits: 3
  Notification ID: <uuid>
  ```
- **Terminal 3 (Tuition):**
  ```text
  [TUITION] Student: SV001
  Course: INT3306
  Credits: 3
  Price per credit: 500000 VND
  Total: 1500000 VND
  Cumulative student tuition: 1500000 VND
  ```
- **Terminal 4 (Timetable):**
  ```text
  [TIMETABLE] Student: SV001
  Registered courses:
  - INT3306 (3 credits)
  ```
- Verify stored registration via REST:
  ```bash
  curl -s http://localhost:8081/api/registrations | jq .
  ```

---

## Scenario 2: Multiple Registrations (5 Courses)

Register 5 different courses for student `SV002`:

```bash
for course in "INT3306:3" "INT3401:3" "INT3110:4" "INT3507:2" "INT3209:3"; do
  cid="${course%%:*}"
  cr="${course##*:}"
  curl -s -X POST http://localhost:8081/api/registrations \
    -H "Content-Type: application/json" \
    -d "{\"studentId\":\"SV002\",\"courseId\":\"$cid\",\"credits\":$cr}"
  echo ""
done
```

### Expected Verification
- Total credits for `SV002` = `3 + 3 + 4 + 2 + 3 = 15 credits`.
- **Email Service:** Prints 5 distinct `[EMAIL]` messages with 5 unique `notificationId`s.
- **Tuition Service:** Prints 5 `[TUITION]` calculations ending with `Cumulative student tuition: 7500000 VND` (`15 * 500000`).
- **Timetable Service:** Final output lists all 5 courses for `SV002`.

---

## Scenario 3: Stop One Consumer (Consumer Independence & Durability)

1. **Stop `tuition-service`** in Terminal 3 (`Ctrl+C`).
2. Keep `registration-service`, `email-service`, and `timetable-service` running.
3. **Register 5 courses** for student `SV003`:
   ```bash
   for course in "MAT1093:3" "INT2204:4" "INT2210:4" "INT2211:3" "INT2215:3"; do
     cid="${course%%:*}"
     cr="${course##*:}"
     curl -s -X POST http://localhost:8081/api/registrations \
       -H "Content-Type: application/json" \
       -d "{\"studentId\":\"SV003\",\"courseId\":\"$cid\",\"credits\":$cr}"
     echo ""
   done
   ```
4. **Verify while Tuition Service is down:**
   - **Email Service** and **Timetable Service** immediately process all 5 events uninterrupted.
   - In RabbitMQ Management UI -> **Queues**, observe `tuition.registration.queue` shows **Ready: 5** (5 persistent messages buffered safely).
5. **Restart `tuition-service`** in Terminal 3:
   ```bash
   cd tuition-service && TUITION_PRICE_PER_CREDIT=500000 mvn spring-boot:run
   ```
6. **Verify recovery:**
   - `tuition-service` immediately consumes and calculates tuition for all 5 accumulated events (ending at `17 * 500000 = 8500000 VND` for `SV003`).
   - `tuition.registration.queue` drops to **Ready: 0**.

---

## Scenario 4: Add a New Consumer (`Student Statistics Service`)

Demonstrate adding a new consumer that counts registrations per course **without touching `registration-service`**.

### Part A — Live Broker Demonstration (Zero Code Changes to Producer)
1. In RabbitMQ Management UI -> **Queues and Streams** -> **Add a new queue**:
   - Name: `statistics.registration.queue`
   - Durability: `Durable`
2. Open `statistics.registration.queue` -> **Bindings** -> **Add binding from exchange**:
   - From exchange: `registration.events.exchange`
   - Routing key: *(leave blank)*
3. Register a new course via `POST /api/registrations`:
   ```bash
   curl -s -X POST http://localhost:8081/api/registrations \
     -H "Content-Type: application/json" \
     -d '{"studentId":"SV004","courseId":"INT3306","credits":3}'
   ```
4. Check `statistics.registration.queue` in the UI (**Get Message(s)**):
   - The exact registration JSON event arrived in `statistics.registration.queue` while all three existing services also received it — **zero changes or restarts were needed on `registration-service`**.

### Part B — Blueprint for the New Spring Boot Consumer
A new `statistics-service` only needs to declare its own queue + binding and listen:

```java
@Configuration
public class StatisticsRabbitMqConfig {
    @Bean
    public FanoutExchange registrationEventsExchange() {
        return ExchangeBuilder.fanoutExchange("registration.events.exchange").durable(true).build();
    }

    @Bean
    public Queue statisticsQueue() {
        return QueueBuilder.durable("statistics.registration.queue")
                .deadLetterExchange("registration.dlx")
                .deadLetterRoutingKey("statistics.registration.dlq")
                .build();
    }

    @Bean
    public Binding statisticsBinding(Queue statisticsQueue, FanoutExchange registrationEventsExchange) {
        return BindingBuilder.bind(statisticsQueue).to(registrationEventsExchange);
    }
}

@Component
public class StatisticsRegistrationListener {
    @RabbitListener(queues = "statistics.registration.queue", containerFactory = "manualAckContainerFactory")
    public void onRegistration(CourseRegistrationEvent event, Channel channel,
                               @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        // 1. Check processed_notifications by event.notificationId() for idempotency
        // 2. Increment course registration count in statistics-db: course_counts[event.courseId()]++
        // 3. Print: "[STATISTICS] Course INT3306 total registrations: N"
        // 4. channel.basicAck(tag, false);
    }
}
```

---

## Scenario 5: Duplicate Delivery (Idempotency)

Publish the **same** notification twice with the **same** `notificationId` (`demo-dup-001`) directly to `registration.events.exchange` using the RabbitMQ HTTP API (or RabbitMQ Management UI -> **Exchanges** -> `registration.events.exchange` -> **Publish message**):

```bash
PAYLOAD='{"notificationId":"demo-dup-001","studentId":"SV005","courseId":"INT3306","credits":3}'

for attempt in 1 2; do
  echo "Publishing delivery #$attempt..."
  curl -s -u rabbitmq:rabbitmq -X POST \
    http://localhost:15672/api/exchanges/%2F/registration.events.exchange/publish \
    -H "Content-Type: application/json" \
    -d "{
      \"properties\": {\"delivery_mode\": 2, \"content_type\": \"application/json\"},
      \"routing_key\": \"\",
      \"payload\": $(printf '%s' "$PAYLOAD" | jq -Rs .),
      \"payload_encoding\": \"string\"
    }"
  echo ""
done
```

### Expected Verification
- **First delivery:**
  - Email Service prints `[EMAIL] Đã gửi email cho SV005 ... Notification ID: demo-dup-001`.
  - Tuition Service records & prints `Total: 1500000 VND`.
  - Timetable Service adds `INT3306` and prints `SV005`'s course list.
- **Second delivery (identical `notificationId`):**
  - Email Service logs `[EMAIL] Duplicate notification skipped: notificationId=demo-dup-001` — no second email printed.
  - Tuition Service logs `[TUITION] Duplicate notification skipped: notificationId=demo-dup-001` — student is **not** double-charged.
  - Timetable Service logs `[TIMETABLE] Duplicate notification skipped: notificationId=demo-dup-001` — course is **not** added twice.
- Even if you restart a consumer and publish `demo-dup-001` a third time, it is **still skipped** because `processed_notifications` is persisted in H2 on disk.

---

## Bonus Demo: Dead Letter Queue (DLQ) Behavior

Publish an invalid event (`credits: -5`) to `registration.events.exchange`:

```bash
BAD_PAYLOAD='{"notificationId":"demo-bad-001","studentId":"SV999","courseId":"INT3306","credits":-5}'

curl -s -u rabbitmq:rabbitmq -X POST \
  http://localhost:15672/api/exchanges/%2F/registration.events.exchange/publish \
  -H "Content-Type: application/json" \
  -d "{
    \"properties\": {\"delivery_mode\": 2, \"content_type\": \"application/json\"},
    \"routing_key\": \"\",
    \"payload\": $(printf '%s' "$BAD_PAYLOAD" | jq -Rs .),
    \"payload_encoding\": \"string\"
  }"
```

Observe in RabbitMQ Management UI -> **Queues**:
- `email.registration.dlq`: **1 message**
- `tuition.registration.dlq`: **1 message**
- `timetable.registration.dlq`: **1 message**

No consumer crashes, no infinite requeue loop occurs, and the invalid message is preserved safely for inspection.
