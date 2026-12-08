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
  - joins an available lobby in the LOBBY phase or creates a new lobby if none is available
  - output: `204 No Content`
- quit lobby
  - `POST /api/lobby/quit`
  - input: header w/ protocol version & session token
  - removes the player from the current lobby
  - if the player leaves an unfinished match, the opponent automatically wins
  - output: `204 No Content`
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
  - output: `200 OK` with a `LobbyDTO` JSON response

Example response:

```json
{
  "lobbyId": "0",
  "stateVersion": 1,
  "phase": "LOBBY",
  "deadlineMillis": 1796677212474,
  "maxPlayers": 4,
  "players": [
    {
      "username": "Player1",
      "characterName": "Example Character",
      "bot": false
    }
  ]
}
```

- `lobbyId`: lobby identifier
- `stateVersion`: current lobby state version
- `phase`: `LOBBY`, `FIGHT`, `SHOP` or `FINISHED`
- `deadlineMillis`: phase deadline in Unix epoch milliseconds, or `null`
- `maxPlayers`: maximum number of players
- `players`: list of players in the lobby

- match polling
  - `GET /api/fight`
  - input: header w/ protocol version & session token
  - output: `200 OK` with a `MatchDTO` JSON response

Example response:

```json
{
  "matchId": "1",
  "stateVersion": 3,
  "status": "IN_PROGRESS",
  "turnNumber": 1,
  "serverTimeMillis": 1796677212474,
  "turnDeadlineMillis": 1796677242474,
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

- `matchId`: match identifier
- `stateVersion`: current match state version
- `status`: `IN_PROGRESS` or `FINISHED`
- `turnNumber`: current turn number
- `serverTimeMillis`: current server time
- `turnDeadlineMillis`: turn deadline, or `null`
- `matchDeadlineMillis`: match deadline, or `null`
- `self`: combat information of the requesting player
- `opponent`: combat information of the opponent
- `myAbilities`: available abilities
- `mySubmittedAbility`: selected ability, or `null`
- `opponentHasSubmitted`: opponent readiness flag
- `lastTurnEvents`: currently empty because event generation is not implemented
- `winnerId`: winning player identifier, or `null` while the match is running

Timestamps and deadlines use Unix epoch milliseconds.
The opponent's selected ability is not included in the response.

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

- all API endpoints
  - `426` missing or incorrect protocol version


### Implementation notes

- passwords and session tokens are stored as hashes
- successful login replaces the previous session token
- logout invalidates the session token
- changing the password does not invalidate the current session
- deleting an account also removes its session token
- character selection is stored in the account table
- lobby joining, lobby leaving, lobby polling and match polling are implemented
- joining a lobby automatically selects an available lobby or creates a new one
- combat event generation is not implemented yet
- shop phase logic is implemented, but shop REST API endpoints are not implemented yet
- `GET /api/account` is not implemented yet

### Open questions

- error codes for future endpoints -> meanings
- indices -> meanings
- `phase` values -> meanings & content
