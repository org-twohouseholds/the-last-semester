# Backend architecture

## Tech Stack

- Java HTTP framework
  - ✅Javalin
    - simple
    - free choice of libraries (JSON, DB, hashing, ...)
    - manual wiring of libraries
  - ❌Spring Boot
    - many things included
    - industry standard
    - complex to learn (annotation magic, ...)
    - slower
- Database
  - ❌PostgreSQL
  - ✅MySQL (most experience)
  - ❌MariaDB

## State handling

- RAM
  - lobby/tournament
    - ID
    - state version (for polling)
    - players
      - account ID (/ bot flag)
      - last seen (bot takeover)
      - `shared/` (character, perks, CP balance, shop offer, ...)
    - `shared/` tournament bracket (pairings)
    - phase (lobby/fight/shop/finished/...) + deadline
    - running fights
      - state version (for polling)
      - `shared/` (HP, mana, pending actions)
- Database
  - account
    - ID
    - username
    - password hash
    - session token hash
      - expires at?
    - selected character
    - (trophies)

## Various

- runs as `.jar` on Prepaid-Host server
- reverse proxy in front for TLS (e.g. Caddy)
  - standard
- Docker Compose for server & DB
- DB backups?

## Current implementation

### Server

- Java 17
- Javalin (HTTP framework)
- Jackson (JSON serialization)
- HikariCP (database connection pool)
- JDBC (database queries)
- MySQL 8.4
- default server port: 7070

### Server structure

- `Server.java`
  - server configuration
  - REST API endpoints
  - protocol version check
  - session token authentication
- `MessageValidator.java`
  - validation of incoming requests
  - username, password, session token and character ID validation
- `db/AccountStore.java`
  - account creation and deletion
  - password and session token updates
  - character selection
  - database queries using prepared statements
- `security/Passwords.java`
  - password hashing and verification (Argon2id)
- `security/SessionTokens.java`
  - session token generation and hashing (SHA-256)
- `shared/`
  - shared request and response classes
  - protocol version

### Database

- database name: `the_last_semester`
- schema: `server/db/init.sql`
- account table
  - `id`: BIGINT UNSIGNED, primary key, auto-increment
  - `username`: VARCHAR(20), unique, not null
  - `password_hash`: VARCHAR(255), not null
  - `session_token_hash`: CHAR(64), unique, nullable
  - `selected_character_id`: INT, nullable
- session token hash is set to NULL on logout
- selected character is stored in the account table
- database connections are managed by HikariCP

### Docker Compose

- `db`
  - MySQL 8.4
  - persistent database volume (`db_data`)
  - port 3306 exposed on localhost only
  - health check before starting the app
- `app`
  - Eclipse Temurin Java 17 JRE
  - runs as non-root user
  - connects to the database via `db:3306`
- `proxy`
  - configured for HTTPS on port 443
  - Caddy configuration
  - persistent volume (`caddy_data`)
- database passwords provided via Docker secrets
- log rotation enabled via local logging driver

### Open points

- lobby and tournament state handling
- session token expiration
- database backups
