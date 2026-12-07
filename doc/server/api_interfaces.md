# REST API interfaces

## Use cases, `API`, example input & output

### Account/Auth

- register
  - `POST /api/auth/register`
  - input: header w/ protocol version & `{ username, password }`
  - output: `{ session_token }`
- login
  - `POST /api/auth/login`
  - input: header w/ protocol version & `{ username, password }`
  - output: `{ session_token }`
- logout
  - `POST /api/auth/logout`
  - input: header w/ protocol version & session token
  - output: HTTP status code
- delete account
  - `POST /api/account/delete` (DELETE poorly supports body)
  - input: header w/ protocol version & session token + `{ password }`
  - output: HTTP status code
- delete account with username and password
  - `POST /api/account/delete-with-credentials`
  - Send the `protocol-version` header and `{ username, password }` in the JSON body.
  - Returns `204 No Content` on success.
- change password
  - `PUT /api/account/password`
  - input: header w/ protocol version & session token + `{ old_password, new_password }`
  - output: HTTP status code
- ❓get username (& check session_token validity)
  - `GET /api/account`
  - input: header w/ protocol version & session token
  - output: `{ username }`
- (get trophies)
- (update settings)

### Characters

- select character
  - `POST /api/character/select`
  - input: header w/ protocol version & session token + `{ character_id }`
  - output: HTTP status code
- **NOT** view all/specific character (client-side)

### Tournament (Lobby & Fight)


- join lobby
  - `POST /api/lobby/join`
  - input: header w/ protocol version & session token
  - optional query parameter: `lobbyId`
  - without `lobbyId`: automatically join an available lobby or create a new one
  - with `lobbyId`: join the specified existing lobby
  - example: `POST /api/lobby/join?lobbyId=0`
  - output: HTTP status code
    - `204`: successfully joined the lobby
    - `400`: invalid or empty lobby ID
    - `401`: missing or invalid session token
    - `404`: lobby not found
    - `409`: already in a lobby, lobby is full or lobby has already started
    - `426`: missing or unsupported protocol version

- quit lobby
  - `POST /api/lobby/quit`
  - input: header w/ protocol version & session token
  - output: HTTP status code
- select action
  - `POST /api/fight/select`
  - input: header w/ protocol version & session token + `{ tournament, fight, turn, actionIndex }`
  - output: HTTP status code
- (create lobby)
- (kick lobby member)

### Polling

- lobby polling
  - `GET /api/lobby`
  - input: header w/ protocol version & session token
  - output: `{ phase, ... }`
- match polling
  - `GET /api/fight`
  - input: header w/ protocol version & session token
  - output: `{ ... }`

### Shop

- choose perk
  - `POST /api/shop/buy`
  - input: header w/ protocol version & session token + `{ tournament, fight, perkIndex }`
  - output: HTTP status code
- (re-roll perks)


### Protocol and authentication

- local testing URL: `http://127.0.0.1:7070` (requires local port mapping)
- protocol version: `1.0.0`
- protocol header: `protocol-version`
- session token header: `Authorization: Bearer <session_token>`
- JSON requests: `Content-Type: application/json`

### Input validation

- username: 3-20 characters (letters, digits and underscore)
- password (register/login): 15-128 characters
- old password: must not be empty
- new password: 15-128 characters
- password (delete account): must not be empty
- session token: 44 characters in Base64 format
- character ID: integer between 0 and 3 (mapping not decided yet)

### HTTP status codes

- register
  - `201` account created
  - `400` invalid input
  - `409` username already taken (MySQL)
- login
  - `200` login successful
  - `400` invalid input
  - `401` incorrect password
  - `404` account not found
- logout
  - `204` logout completed (also for unknown tokens with valid format)
  - `401` missing or invalid token format
- delete account
  - `204` account deleted
  - `400` invalid request body
  - `401` missing or invalid session token
  - `403` incorrect password
  - `409` account changed before deletion
- delete account with username and password
  - `204` account deleted
  - `400` invalid request body
  - `403` unknown username or incorrect password
  - `409` account changed before deletion
- change password
  - `204` password changed
  - `400` invalid input
  - `401` missing or invalid session token
  - `403` incorrect old password
  - `409` concurrent changes
- select character
  - `204` character selected
  - `400` invalid character ID or request body
  - `401` missing or invalid session token
- all API endpoints
  - `426` missing or incorrect protocol version

### Implementation notes

- passwords and session tokens are stored as hashes
- successful login replaces the previous session token
- logout invalidates the session token
- changing the password does not invalidate the current session
- deleting an account also removes its session token
- character selection is stored in the account table
- tournament and shop endpoints are planned but not implemented in the current server version
- `GET /api/account` is not implemented yet

### Open questions

- error codes for future endpoints -> meanings
- indices -> meanings
- `phase` values -> meanings & content
