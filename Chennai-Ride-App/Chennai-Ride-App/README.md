# Chennai Ride App

A complete Object-Oriented Programming (OOP) ride-hailing engine for Chennai written in **Core Java 17** (`chennai-ride-core`), accompanied by an independent **Spring Boot 3 REST API & Swagger UI** module (`chennai-ride-api`).

---

## Architecture

The workspace contains two cleanly separated modules:

```text
chennai-ride-app/
├── chennai-ride-core/           # Module A: Pure Java 17 JDK-only business engine
│   └── src/com/ridehailing/
│       ├── app/                 # ChennaiRideApp (12-scenario simulated day), ChennaiWorld (seed)
│       ├── model/common/        # Money, Location, ServiceArea, ChennaiPlaces
│       ├── model/user/          # User, Customer, Captain, CaptainStatus
│       ├── model/vehicle/       # Vehicle, Bike, Auto, Cab, CabEconomy, CabPremium, VehicleType
│       ├── model/ride/          # Ride, RideRequest, RideStatus, FareEstimate, FareReceipt, ...
│       ├── model/payment/       # Payable, UpiPayment, CashPayment, WalletPayment, ...
│       ├── notification/        # Notifier, PushNotifier, SmsNotifier, WhatsAppNotifier, NotificationLog, RideEvent
│       ├── service/             # RideService, MatchingService, FareService, PaymentService,
│       │                        # EarningsService, RatingService, CaptainService, CustomerService
│       ├── time/                # SimulatedClock
│       ├── exception/           # RideHailingException checked hierarchy
│       └── check/               # SelfCheck (31 automated checks)
├── chennai-ride-api/            # Module B: Spring Boot 3.5.7 + Springdoc OpenAPI / Swagger UI
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/main/java/com/ridehailing/api/
│       ├── config/              # OpenApiConfig, RideEngineConfig
│       ├── controller/          # Catalog, Customer, Captain, Ride, Report, DevTools controllers
│       ├── service/             # RideEngineFacade (delegates to core services, no duplicated logic)
│       ├── dto/                 # Validated request/response records with OpenAPI schemas
│       └── exception/           # GlobalExceptionHandler (@RestControllerAdvice)
├── docs/
│   ├── ARCHITECTURE.md          # Mermaid architecture, class, and state diagrams
│   └── API.md                   # Complete REST endpoint & error reference
├── build.bat                    # Windows build & execution script (javac --release 17)
├── build.sh                     # Linux/macOS build & execution script (javac --release 17)
└── output.txt                   # Verified full output of SelfCheck & ChennaiRideApp
```

---

## Requirements

- **Java 17+** (`javac --release 17` compatibility verified)
- **Maven Wrapper** included in `chennai-ride-api/` (`mvnw` / `mvnw.cmd`) — no global `mvn` install required

---

## Build & Run Instructions

### 1. Core Java Module (`chennai-ride-core` — JDK Only)

**Windows:**
```bat
build.bat
```

**Linux / macOS:**
```bash
chmod +x build.sh
./build.sh
```

**Manual `javac --release 17` commands (Windows PowerShell):**
```powershell
mkdir chennai-ride-core\out
$files = Get-ChildItem -Path chennai-ride-core\src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac --release 17 -encoding UTF-8 -d chennai-ride-core\out $files
java -Dstdout.encoding=UTF-8 -cp chennai-ride-core\out com.ridehailing.check.SelfCheck
java -Dstdout.encoding=UTF-8 -cp chennai-ride-core\out com.ridehailing.app.ChennaiRideApp
```

### 2. REST API & Swagger UI (`chennai-ride-api`)

Run automated Spring Boot MockMvc tests:
```bat
cd chennai-ride-api
mvnw.cmd test
```

Start the Spring Boot REST API on port `8080`:
```bat
cd chennai-ride-api
mvnw.cmd spring-boot:run
```

- **Swagger UI:** http://localhost:8080/swagger-ui/index.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

For full endpoint documentation, see [docs/API.md](docs/API.md). For architecture and Mermaid diagrams, see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## OOPs Concepts Mapping

| OOPs Concept | Implementation in `chennai-ride-core` |
|---|---|
| **Encapsulation** | All fields are `private`. `Ride` has **no `setStatus()`**; state changes occur only through validated domain methods (`assignCaptain()`, `markArrived()`, `start()`, `complete()`, `cancel()`). `Customer.getRideHistory()` returns an unmodifiable list. |
| **Abstraction (Abstract Classes)** | `User` (`getRole()`), `Vehicle` (rate-card and speed contracts), and `Cab` (`luggageCapacity()`). |
| **Abstraction (Interfaces)** | `Payable` (`pay()`, `method()`, `status()`, `resultMessage()`) and `Notifier` (`notify()`, `handles()`). |
| **Hierarchical Inheritance** | `User -> Customer / Captain`; `Vehicle -> Bike / Auto / Cab`. |
| **Multilevel Inheritance** | `Vehicle -> Cab -> CabEconomy / CabPremium`. |
| **Runtime Polymorphism** | `Vehicle.calculateBaseFare(double, long)` is implemented once as `final` in `Vehicle` and calls overridden `baseFare()`, `perKmRate()`, `perMinuteRate()`, and `minimumFare()` on the concrete subclass. |
| **Dynamic Method Dispatch** | `PaymentService.processPayment()` calls `payable.pay(amount)` without using `instanceof`. `RideService.notifyAll()` iterates `List<Notifier>` calling `notifier.handles(event)` and `notifier.notify(...)` without concrete-type checks. |
| **Method Overloading** | `Captain` has 3 constructors chained via `this(...)`; `Vehicle` subclasses chain 2 constructors via `this(...)`; `Money.of(...)` has 3 factories; `RideService.bookRide(...)` has 3 overloads. |
| **Composition** | `Captain` holds a `private final Vehicle` required at construction. |
| **Aggregation** | `Ride` references an existing `Customer` and `Captain`. |
| **Immutability / Value Objects** | `Money` (backed by `BigDecimal`, scale 2 `HALF_UP`), `Location`, `RideRequest`, `FareEstimate`, `FareReceipt`, `OutstandingFee`, `TimelineEntry`. |
| **Enums with Fields & Methods** | `VehicleType`, `RideStatus`, `CaptainStatus`, `PaymentMethod`, `PaymentStatus`, `CancellationReason`. |
| **Static Members** | Entity ID generators (`Customer.nextId`, `Captain.nextId`, `Ride.nextId`), `Money.ZERO`, `EarningsService.COMMISSION_PERCENT`, `FareReceipt.GST_PERCENT`, `ChennaiPlaces` constants. |
| **`final` Keyword** | `final` classes (`Money`, `Location`, `Bike`, `Auto`, `CabEconomy`, `CabPremium`, `FareReceipt`), `final` methods (`Vehicle.calculateBaseFare()`, `User.equals()`, `User.hashCode()`, `User.moveTo()`), `final` fields. |
| **`equals()` / `hashCode()` / `toString()`** | Entity ID equality on `User` and `Ride`; coordinate equality on `Location`; registration plate equality on `Vehicle`; numeric value equality on `Money`. |
| **Custom Checked Exceptions** | `RideHailingException` hierarchy (`InvalidBookingException`, `OutOfServiceAreaException`, `ActiveRideExistsException`, `PaymentPendingException`, `NoCaptainAvailableException`, `CaptainNotEligibleException`, `CaptainBusyException`, `InvalidRideStatusException`, `InvalidOtpException`, `InsufficientWalletBalanceException`). |
| **Static Nested Classes** | `EarningsService.DayEarnings`, `NotificationLog.Entry`, `CancellationReason.Party`. |

---

## Checked vs. Unchecked Exceptions Design

- **Checked (`RideHailingException` hierarchy):** Used for expected **business outcomes** that callers must explicitly handle and recover from or report gracefully — e.g. out-of-service-area coordinates, active ride conflicts, payment pending blocks, insufficient wallet balance, invalid OTPs (carrying `attemptsLeft`), or no captain available.
- **Unchecked (`IllegalArgumentException`, `IllegalStateException`, `UnsupportedOperationException`):** Used for **programming contract violations** and invalid invariants that represent caller bugs rather than recoverable business flows — e.g. negative `Money`, malformed Tamil Nadu vehicle plates, null arguments, trying to mutate `Customer.getRideHistory()`, or reusing a single-use `Payable` instance.

---

## Key Business Rules Summary

- **Money & Precision:** `BigDecimal` only, scale 2, `HALF_UP`, never negative.
- **Service Area:** Latitude `12.80–13.20`, Longitude `80.00–80.32`. Peak hours: 8–11 AM & 5–9 PM. Night hours: 11 PM–5 AM (+20% surcharge).
- **Matching:** Nearest eligible captain within `7.5 km`; max `3` rejections; cash rides blocked if captain dues `> ₹500`.
- **Cancellations & No-Show:** Free within `2 min` of assignment; late cancel fee (`₹20` Bike / `₹30` others) or `5 min` no-show fee (`₹25`–`₹50`) carried forward as `OutstandingFee` on next completed ride.
- **Accounting:** `20%` platform commission on net ride fare and on previous fees; `5%` GST; `EarningsService.isBalanced()` enforces paisa-level reconciliation.
- **Worked Examples:**
  - Example 1 (Day Cab Economy, 10 km, 25 min): **₹238.88**
  - Example 2 (Night Auto, 8 km, 20 min, 1.2x surge, 6 min wait, `FIRSTRIDE`, ₹25 fee): **₹178.00**
  - Example 3 (Cash split of Example 2): Ride captain **₹115.62**, no-show captain **₹20.00**, commission **₹33.90**, GST **₹8.48**, dues added **₹62.38**

---

## Testing & Verification

- **`SelfCheck`** (`com.ridehailing.check.SelfCheck`): **31 automated checks** covering rounding, validation, Worked Examples 1–3, surge, lifecycle state machine, OTP lockout, cancellation fees, wallet insufficiency, UPI outage/retry, matching rules, notifications, Open/Closed Principle (`WhatsAppNotifier`), and `EarningsService.isBalanced()`.
- **`ChennaiRideApp`** (`com.ridehailing.app.ChennaiRideApp`): Runs all **12 simulated-day scenarios** from 8:30 AM to 11:30 PM with deterministic output (`SimulatedClock` + seeded `Random`).
- **`ChennaiRideApiApplicationTests`**: Spring Boot `MockMvc` tests verifying Swagger UI, `/v3/api-docs`, vehicle catalog, fare estimates, full ride lifecycle, protected OTP access (`403`/`200`), ratings, notifications, and balanced earnings.
