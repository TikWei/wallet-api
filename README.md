# wallet-api

A Spring Boot e-wallet REST API with layered architecture:

- Controllers for HTTP endpoints
- Services for business rules and transactions
- Repositories for persistence
- Global exception handling
- JWT authentication

## Main API flow

1. Register a user.
2. Copy the returned `accessToken`.
3. Send protected wallet requests with `Authorization: Bearer <token>`.

## Endpoints

### Auth

`POST /api/v1/auth/register`

```json
{
  "fullName": "Jane Student",
  "email": "jane@example.com",
  "password": "password123"
}
```

`POST /api/v1/auth/login`

```json
{
  "email": "jane@example.com",
  "password": "password123"
}
```

### Wallet

`GET /api/v1/wallet`

`POST /api/v1/wallet/deposit`

```json
{
  "amount": 100.00,
  "idempotencyKey": "deposit-001"
}
```

`POST /api/v1/wallet/withdraw`

```json
{
  "amount": 25.00,
  "idempotencyKey": "withdraw-001"
}
```

`POST /api/v1/wallet/transfer`

```json
{
  "recipientEmail": "recipient@example.com",
  "amount": 10.00,
  "idempotencyKey": "transfer-001"
}
```

`GET /api/v1/wallet/transactions`

## Run tests

```bash
./mvnw test
```

On Windows:

```powershell
.\mvnw.cmd test
```

## Run the full app

Start Spring Boot:

```powershell
.\mvnw.cmd spring-boot:run
```

Then open:

```text
http://localhost:8000
```

The frontend is served from `src/main/resources/static` and connects to the backend with these same-origin API routes:

- `/api/v1/auth/register`
- `/api/v1/auth/login`
- `/api/v1/wallet`
- `/api/v1/wallet/deposit`
- `/api/v1/wallet/withdraw`
- `/api/v1/wallet/transfer`
- `/api/v1/wallet/transactions`

## Production notes

- Replace `app.jwt.secret` with a strong environment-specific secret.
- Use PostgreSQL or MySQL instead of H2 outside local development.
- Add Flyway or Liquibase before using this with a persistent database.
- Keep all money values as `BigDecimal`, never `double`.
- Use idempotency keys for money-moving requests from clients.
