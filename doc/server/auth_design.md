# Authentication Design

- HTTPS
- accounts
  - username: unique (case-insensitive), 3-20 characters
  - password: min. 15 characters
    - stored as salted hash (random salt, Argon2id)
  - (rate-limit failed logins)
- login -> session token (random)
  - client sends with every request (for authentication)
    - as `Authorization: Bearer <session_token>` header (standard → redacted in proxy logs, never cached)
  - server stores hash in database
  - deleted on logout
  - expires? (30d?)
- (Spring Boot Security?)


## Current implementation

- accounts
  - username: 3-20 characters (letters, digits and underscore)
  - password: 15-128 characters
  - password hashing: Argon2id with random salt
    - iterations: 2
    - memory: 19 MiB
    - parallelism: 1
  - passwords are never stored as plain text

- session token
  - generated using `SecureRandom` (32 random bytes)
  - Base64 encoded (44 characters)
  - stored as SHA-256 hash in the database
  - generated on registration and successful login
  - successful login replaces the previous token
  - invalidated on logout or account deletion
  - a successful password change replaces the password hash and session token hash in one database update
  - the previous token immediately stops working. The server returns the replacement in the `session_token` field of the `200 OK` JSON response.
  - no expiration implemented yet

- account deletion
  - requires session token and password
  - alternatively possible with username and password

- open points
  - rate limiting for failed logins
  - session token expiration

