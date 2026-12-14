# Chennai Ride App — REST API Documentation

Base URL: `http://localhost:8080`  
Swagger UI: `http://localhost:8080/swagger-ui/index.html`  
OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Seeded Data on Startup

On boot, `ChennaiWorld` seeds the simulated clock at `2026-12-14T08:30:00` with:
- **5 Customers**: `CUS-1001` (Arun Kumar at Egmore), `CUS-1002` (Priya Sundaram at T. Nagar), `CUS-1003` (Vikram Natarajan at Chennai Central), `CUS-1004` (Divya Krishnan at Adyar), `CUS-1005` (Meena Subramanian at Guindy)
- **10 Captains**: `CAP-2001`..`CAP-2010` covering all 4 vehicle types (including `CAP-2002` in `KYC_PENDING`, `CAP-2004` at ₹485 dues, `CAP-2005` at ₹540 dues, `CAP-2006` with 10 km max preferred trip distance, and `CAP-2003` with 5 past ratings averaging 3.40)

Locations can be supplied either by landmark name (`"Egmore"`, `"T. Nagar"`, `"Chennai Central"`, `"Koyambedu"`, `"Chennai Airport"`, `"Tambaram"`, `"Chromepet"`, `"Perungudi"`, `"Sholinganallur"`, `"Guindy"`, `"Adyar"`, `"Anna Nagar"`, `"Velachery"`, `"Mylapore"`) or with explicit `latitude` and `longitude`.

---

## Endpoints Overview

### 1. Catalog
| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/vehicles/types` | List vehicle categories, rate cards, seats, speeds, and fees |
| `GET` | `/api/v1/locations` | List predefined ChennaiPlaces landmarks |

### 2. Customers
| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/customers` | Register a new customer (`201 Created`) |
| `GET` | `/api/v1/customers` | List all customers |
| `GET` | `/api/v1/customers/{customerId}` | Get customer profile |
| `POST` | `/api/v1/customers/{customerId}/wallet/top-up` | Top up wallet (`₹1` – `₹10,000`) |
| `GET` | `/api/v1/customers/{customerId}/wallet` | Get wallet balance and outstanding fees |
| `GET` | `/api/v1/customers/{customerId}/rides` | Get customer ride history |

### 3. Captains
| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/captains` | Register captain + Tamil Nadu vehicle (`201 Created`) |
| `GET` | `/api/v1/captains` | List all captains |
| `GET` | `/api/v1/captains/{captainId}` | Get captain profile |
| `POST` | `/api/v1/captains/{captainId}/verify-kyc` | Verify KYC (`KYC_PENDING` → `OFFLINE`) |
| `POST` | `/api/v1/captains/{captainId}/online` | Go online at a location (`OFFLINE` → `AVAILABLE`) |
| `POST` | `/api/v1/captains/{captainId}/offline` | Go offline (blocked if `ON_RIDE`) |
| `POST` | `/api/v1/captains/{captainId}/settle-dues` | Clear cash dues owed |
| `GET` | `/api/v1/captains/{captainId}/earnings` | Daily earnings ledger for captain |
| `GET` | `/api/v1/captains/{captainId}/ratings` | Captain rating summary and flagged status |

### 4. Rides
| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/rides/estimates` | Fare estimates across all 4 vehicle types |
| `POST` | `/api/v1/rides` | Book a ride (`201 Created`) |
| `GET` | `/api/v1/rides` | List all rides |
| `GET` | `/api/v1/rides/{rideId}` | Get ride details & timeline (no OTP exposed) |
| `POST` | `/api/v1/rides/{rideId}/dispatch` | Match nearest eligible captain |
| `POST` | `/api/v1/rides/{rideId}/arrive` | Mark captain arrived (enforces ETA & 100 m radius) |
| `POST` | `/api/v1/rides/{rideId}/verify-otp` | Verify OTP without exposing internal OTP |
| `POST` | `/api/v1/rides/{rideId}/start` | Verify OTP (max 3 tries) and start ride |
| `POST` | `/api/v1/rides/{rideId}/change-destination` | Change destination mid-trip (once per ride) |
| `POST` | `/api/v1/rides/{rideId}/end-early` | End trip early and process prorated payment |
| `POST` | `/api/v1/rides/{rideId}/complete` | Reach destination and pay with requested method |
| `POST` | `/api/v1/rides/{rideId}/pay` | Complete/pay ride using `UPI`, `CASH`, or `WALLET` |
| `POST` | `/api/v1/rides/{rideId}/retry-payment` | Retry payment on `PAYMENT_PENDING` ride |
| `POST` | `/api/v1/rides/{rideId}/cancel` | Cancel ride (`CUSTOMER` or `CAPTAIN` no-show) |
| `POST` | `/api/v1/rides/{rideId}/rate-captain` | Customer rates captain (1–5 stars) |
| `POST` | `/api/v1/rides/{rideId}/rate-customer` | Captain rates customer (1–5 stars) |

### 5. Reports & Notifications
| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/ratings/leaderboard` | Ranked captain leaderboard |
| `GET` | `/api/v1/ratings/flagged` | Captains with `< 4.0` average across `>= 5` ratings |
| `GET` | `/api/v1/reports/earnings` | End-of-day reconciliation report (`booksBalanced`) |
| `GET` | `/api/v1/notifications` | All Push & SMS notifications |
| `GET` | `/api/v1/notifications/users/{userId}` | Notifications for a specific user |

### 6. Protected Dev & Simulation Tools
| Method | Path | Description |
|---|---|---|
| `GET` | `/api/v1/dev/clock` | View current simulated clock time |
| `POST` | `/api/v1/dev/clock/advance` | Advance simulated clock by `minutes` |
| `POST` | `/api/v1/dev/upi-outage` | Toggle UPI outage for a bank handle (e.g. `okicici`) |
| `GET` | `/api/v1/dev/rides/{rideId}/otp` | Retrieve OTP for testing; **requires `X-Demo-Key: chennai-dev-otp-key`** (`403 Forbidden` otherwise) |

---

## Error Responses

All errors return a uniform `ApiErrorResponse` JSON payload:

```json
{
  "timestamp": "2026-12-14T09:15:00",
  "status": 409,
  "code": "PAYMENTPENDINGEXCEPTION",
  "message": "Customer CUS-1002 has an unpaid ride (RIDE-5011) in PAYMENT_PENDING",
  "path": "/api/v1/rides",
  "details": []
}
```

HTTP status mapping:
- `400 Bad Request`: `InvalidBookingException`, `OutOfServiceAreaException`, `InvalidOtpException`, `MethodArgumentNotValidException`, `IllegalArgumentException`
- `402 Payment Required`: `InsufficientWalletBalanceException`
- `403 Forbidden`: `DemoAccessDeniedException` (missing/wrong `X-Demo-Key`)
- `404 Not Found`: Missing entity IDs (`Customer`, `Captain`, `Ride`)
- `409 Conflict`: `ActiveRideExistsException`, `PaymentPendingException`, `InvalidRideStatusException`, `CaptainBusyException`, `CaptainNotEligibleException`, `NoCaptainAvailableException`, `IllegalStateException`
