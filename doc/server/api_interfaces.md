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
  - Returns `200 OK` with JSON `{ "session_token": "<replacement token>" }` and `Cache-Control: no-store`.
  - The old token is immediately invalid. Use the replacement for subsequent requests. If the response lacks a usable token, sign in again with the new password.
- ❓get username (& check session_token validity)
  - `GET /api/account`
  - input: header w/ protocol version & session token
  - output: `{ username }`
- get trophy count
  - `GET /api/account/trophies`
  - input: header w/ protocol version & session token
  - output: `{ trophyCount: number }`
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
  - output: HTTP status code
- quit lobby
  - `POST /api/lobby/quit`
  - input: header w/ protocol version & session token
  - output: HTTP status code
- select action
  - `POST /api/fight/select`
  - input: header w/ protocol version & session token + `{ lobbyId, matchId, turn, ability }`
  - output: HTTP status code
- (create lobby)
- (kick lobby member)


### Polling

- lobby polling
  - `GET /api/lobby`
  - input: header w/ protocol version & session token
  - output: JSON response
  - Each snapshot includes the current `serverTimeMillis`, even when `stateVersion` is unchanged.
    For the countdown, subtract it from `deadlineMillis` and use a monotonic clock between polls.

Example response:

```json
{
  "lobbyId": "0",
  "stateVersion": 1,
  "phase": "LOBBY",
  "serverTimeMillis": 1796761496165,
  "deadlineMillis": 1796761506165,
  "maxPlayers": 2,
  "players": [
    {
      "username": "Player1",
      "characterName": "The Hacker",
      "bot": false
    }
  ]
}
```

- match polling
  - `GET /api/fight`
  - Protocol 2.0.0 treats `lastTurnEvents` entries whose `abilityName` starts with `Passive: ` as effects. Apply them in sequence without playing an attack animation.
  - input: header w/ protocol version & session token
  - output: JSON response

Example response:

```json
{
  "matchId": "1",
  "stateVersion": 3,
  "status": "IN_PROGRESS",
  "turnNumber": 1,
  "serverTimeMillis": 1796761506165,
  "turnDeadlineMillis": 1796761536165,
  "matchDeadlineMillis": null,
  "self": {
    "combatantId": "1",
    "name": "Player1",
    "maxHP": 100,
    "currentHP": 100,
    "maxEnergy": 100,
    "currentEnergy": 80
  },
  "opponent": {
    "combatantId": "2",
    "name": "Player2",
    "maxHP": 100,
    "currentHP": 90,
    "maxEnergy": 100,
    "currentEnergy": 70
  },
  "myAbilities": [
    {
      "name": "Example Attack",
      "baseDamage": 10,
      "energyCost": 5,
      "speed": 10,
      "description": "Deals damage to the opponent"
    }
  ],
  "mySubmittedAbility": null,
  "opponentHasSubmitted": false,
  "lastTurnEvents": [],
  "winnerId": null
}
```

### Shop

- get shop offers
  - `GET /api/shop`
  - input: header w/ protocol version & session token
  - output: `ShopDTO`
- choose perk
  - `POST /api/shop/buy`
  - input: header w/ protocol version & session token + `{ lobbyId, stateVersion, offerIndex }`
  - output: HTTP status code
- (re-roll perks)


### Protocol and authentication

- local testing URL: `http://127.0.0.1:7070` (requires local port mapping)
- protocol version: `2.0.0`
- protocol header: `protocol-version`
- session token header: `Authorization: Bearer <session_token>`
- JSON requests: `Content-Type: application/json`

### Input validation

- username: 3-20 characters (letters, digits and underscore)
- password (register/login): 15-128 characters
- old password: 15-128 characters
- new password: 15-128 characters
- password (both account deletion endpoints): 15-128 characters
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
  - `401` `Invalid credentials` for an unknown username or incorrect password
- logout
  - `204` logout completed (also for unknown tokens with valid format)
  - `401` missing or invalid token format
- delete account
  - `204` account deleted
  - `400` invalid request body, including a password outside 15-128 characters (`Expected a JSON body with a password`)
  - `401` missing or invalid session token
  - `403` `Incorrect password`
  - `409` account changed before deletion
- delete account with username and password
  - `204` account deleted
  - `400` invalid request body, including a password outside 15-128 characters (`Expected a JSON body with a password`)
  - `403` `Invalid credentials` for an unknown username or incorrect password
  - `409` account changed before deletion
- change password
  - `200` password changed and previous session invalidated. The JSON body contains the new `session_token`.
  - `400` JSON body is `null` (`A JSON body with two passwords is required`)
  - `400` missing, null or empty password (`Old password is required` or `New password is required`)
  - `400` non-empty old or new password outside the allowed length (`Old password must be 15-128 characters long` or `New password must be 15-128 characters long`)
  - `400` malformed request (`Invalid password change request`)
  - `401` missing or invalid session token
  - `403` incorrect old password of valid length
  - `409` concurrent changes
- select character
  - `204` character selected
  - `400` invalid character ID or request body
  - `401` missing or invalid session token
- join lobby
  - `204` successfully joined a lobby
  - `401` missing or invalid session token
  - `409` player is already in a lobby
- quit lobby
  - `204` successfully left the lobby
  - `401` missing or invalid session token
  - `409` player is not in a lobby
- lobby polling
  - `200` lobby state returned successfully
  - `401` missing or invalid session token
  - `409` player is not in a lobby
- match polling
  - `200` match state returned successfully
  - `401` missing or invalid session token
  - `409` player is not in a lobby or not in a match
- select action
  - `204` ability submitted
  - `400` invalid request or unavailable ability
  - `401` missing or invalid session token
  - `404` `Lobby not found` if `lobbyId` does not match the player's current lobby
  - `404` `Match not found` if the player has no matching `matchId` in that lobby
  - `409` player is not in a lobby, turn is stale or action cannot be submitted
- choose perk
  - `204` perk selected
  - `400` invalid request, including a negative `offerIndex` (`Invalid offer index`)
  - `401` missing or invalid session token
  - `400` `Invalid offer index` if the zero-based index is at least the number of offers in the current open shop
  - `409` `The shop selection can no longer be applied` for a closed shop, stale version or completed selection
  - `409` player is not in a lobby or the lobby ID does not match
- all API endpoints
  - `426` missing or incorrect protocol version

### Implementation notes

- passwords and session tokens are stored as hashes
- successful login replaces the previous session token
- logout invalidates the session token
- changing the password does not invalidate the current session
- deleting an account also removes its session token
- character selection is stored in the account table
- tournament endpoints are planned but not implemented in the current server version
- `GET /api/account` is not implemented yet

### Open questions

- error codes for future endpoints -> meanings
- indices -> meanings
- `phase` values -> meanings & content
