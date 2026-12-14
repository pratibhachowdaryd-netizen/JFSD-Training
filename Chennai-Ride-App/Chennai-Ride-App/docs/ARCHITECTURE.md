# Chennai Ride App — Architecture & Class Diagrams

## 1. Two-Module Architecture

The repository cleanly separates the pure JDK 17 OOP business engine (`chennai-ride-core`) from the REST/OpenAPI delivery layer (`chennai-ride-api`):

```mermaid
flowchart LR
    Client["Swagger UI / HTTP Client"] --> Controllers["chennai-ride-api Controllers"]
    Controllers --> Validation["DTO Validation & @RestControllerAdvice"]
    Controllers --> Facade["RideEngineFacade"]
    Facade --> CoreServices["chennai-ride-core Services"]
    CoreServices --> Domain["chennai-ride-core Domain Models"]
    CoreServices --> Clock["SimulatedClock & Seeded Random"]
    CoreServices --> Notifiers["PushNotifier / SmsNotifier / WhatsAppNotifier"]
```

- **`chennai-ride-core`**: Zero external dependencies, Java 17 JDK only, in-memory domain engine.
- **`chennai-ride-api`**: Spring Boot 3.5.7 + Spring Web + Bean Validation + Springdoc OpenAPI 2.8.14, compiling `../chennai-ride-core/src` directly and delegating all business rules to `ChennaiWorld`.

## 2. Core Domain Class Diagram

```mermaid
classDiagram
    class User {
        <<abstract>>
        -String id
        -String name
        -String phone
        -Location location
        -int ratingCount
        -int ratingTotal
        +getRole()* String
        #moveTo(Location) void
        +receiveRating(int) void
        +getAverageRating() double
        +equals(Object) boolean
        +hashCode() int
    }

    class Customer {
        -String upiId
        -Money walletBalance
        -List~Ride~ rideHistory
        -List~OutstandingFee~ outstandingFees
        -Set~String~ usedCoupons
        +topUpWallet(Money) void
        +debitWallet(Money) void
        +getRideHistory() List~Ride~
    }

    class Captain {
        -Vehicle vehicle
        -CaptainStatus status
        -double maxPreferredTripKm
        -Money duesOwed
        -LocalDateTime freeSince
        +verifyKyc() void
        +goOnline(Location, LocalDateTime) void
        +goOffline() void
        +acceptRide(String, LocalDateTime) void
        +finishRide(Location, LocalDateTime) void
        +settleDues() Money
        +isBlockedForCash() boolean
        +isFlagged() boolean
    }

    User <|-- Customer
    User <|-- Captain
    Captain *-- Vehicle : final composition

    class Vehicle {
        <<abstract>>
        -String registrationNumber
        -String model
        -String colour
        +getType()* VehicleType
        +baseFare()* Money
        +perKmRate()* Money
        +perMinuteRate()* Money
        +minimumFare()* Money
        +calculateBaseFare(double, long) Money
        +travelMinutes(double, boolean, boolean) long
    }

    class Bike
    class Auto
    class Cab {
        <<abstract>>
        +luggageCapacity()* int
        +hasAirConditioning() boolean
    }
    class CabEconomy
    class CabPremium

    Vehicle <|-- Bike
    Vehicle <|-- Auto
    Vehicle <|-- Cab
    Cab <|-- CabEconomy
    Cab <|-- CabPremium

    class Ride {
        -String id
        -RideRequest request
        -String otp
        -double lockedSurgeMultiplier
        -RideStatus status
        -FareReceipt receipt
        -List~TimelineEntry~ timeline
        +assignCaptain(Captain, LocalDateTime, LocalDateTime) void
        +markArrived(LocalDateTime) void
        +start(String, LocalDateTime, long) void
        +changeDestination(Location, LocalDateTime, long) void
        +endEarly(LocalDateTime) void
        +complete(PaymentMethod, LocalDateTime) void
        +cancel(CancellationReason, Party, Money, LocalDateTime) void
    }

    Ride o-- Customer : aggregation
    Ride o-- Captain : aggregation
    Ride *-- FareReceipt
    Ride *-- RideRequest

    class Payable {
        <<interface>>
        +pay(Money) PaymentStatus
        +method() PaymentMethod
        +status() PaymentStatus
        +resultMessage() String
    }

    class UpiPayment
    class CashPayment
    class WalletPayment
    Payable <|.. UpiPayment
    Payable <|.. CashPayment
    Payable <|.. WalletPayment

    class Notifier {
        <<interface>>
        +notify(User, RideEvent, String) void
        +handles(RideEvent) boolean
    }

    class PushNotifier
    class SmsNotifier
    class WhatsAppNotifier
    Notifier <|.. PushNotifier
    Notifier <|.. SmsNotifier
    Notifier <|.. WhatsAppNotifier
```

## 3. Ride State Machine

```mermaid
stateDiagram-v2
    [*] --> REQUESTED
    REQUESTED --> CAPTAIN_ASSIGNED : assignCaptain()
    REQUESTED --> CANCELLED : cancel() / NO_CAPTAIN_AVAILABLE
    CAPTAIN_ASSIGNED --> CAPTAIN_ARRIVED : markArrived()
    CAPTAIN_ASSIGNED --> REQUESTED : reopenAfterCaptainCancellation()
    CAPTAIN_ASSIGNED --> CANCELLED : cancel()
    CAPTAIN_ARRIVED --> IN_PROGRESS : start(validOtp)
    CAPTAIN_ARRIVED --> CANCELLED : 3 wrong OTPs / no-show / customer cancel
    IN_PROGRESS --> COMPLETED : complete() [payment SUCCESS]
    IN_PROGRESS --> PAYMENT_PENDING : markPaymentPending() [payment FAILED]
    PAYMENT_PENDING --> COMPLETED : retryPayment() [payment SUCCESS]
```
