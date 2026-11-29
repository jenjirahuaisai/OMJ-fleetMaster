# Accounts and security

## Flow

1. `POST /api/v1/auth/register` creates a pending company and a pending `COMPANY_ADMIN` user in one transaction.
2. A cryptographically random, 24-hour verification token is written to the API log for the development demo. Only its SHA-256 hash is stored.
3. `GET /api/v1/auth/verify?token=...` consumes the token and activates both records.
4. `POST /api/v1/auth/login` checks the BCrypt password and returns a 60-minute HS256 JWT.
5. Send that token as `Authorization: Bearer <token>` to protected endpoints.

The JWT contains `sub` (email), `user_id`, `company_id`, and `roles`. Spring converts role values to authorities such as `ROLE_COMPANY_ADMIN`, so feature controllers can use `@PreAuthorize("hasRole('COMPANY_ADMIN')")`.

## Security decisions

- Authentication is stateless; the server creates no HTTP session.
- The signing secret must contain at least 32 bytes. The Compose value is development-only and production must override `JWT_SECRET`.
- Both the signature and configured issuer are validated. Expired tokens are rejected.
- Login errors do not reveal whether an email address exists.
- Three consecutive failed passwords create a 15-minute lock. A successful login clears the counter.
- The runtime database account receives explicit DML grants only; it cannot alter the schema.
- Registration passwords accept 12–72 characters. BCrypt cost 12 is used.

## Downstream authorization

Every business endpoint is authenticated by default. Each feature package should add role checks at controller or service methods and must scope database queries with the authenticated `company_id`; a role alone is not tenant isolation.
