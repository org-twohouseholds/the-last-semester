
# Server testing

## Test setup

- JUnit 5
- H2 (in-memory database)
- Testcontainers with MySQL 8.4
- Docker required for MySQL integration tests
- JaCoCo for code coverage

## Test classes

- `ServerTest.java`
  - protocol version check
  - request validation
  - missing and invalid session tokens
- `RegisterIntegrationTest.java`
  - account registration
  - duplicate usernames
  - account data storage
- `LoginIntegrationTest.java`
  - successful and failed login
  - identical `401` responses for an unknown username and an incorrect password
  - session token handling
  - login after password change
- `SelectCharacterDbTest.java`
  - character selection
  - logout and session invalidation
  - password change
  - account deletion
  - account deletion with username and password
- `PasswordsTest.java`
  - password hashing and verification

## Test execution

Run all server tests from the project root (Windows):

```powershell
.\gradlew.bat :server:app:test
```

Run all tests again without using previous build results:

```powershell
.\gradlew.bat :server:app:test --rerun-tasks
```

Run a specific test class:

```powershell
.\gradlew.bat :server:app:test --tests "*LoginIntegrationTest"
```

Test report:

- `server/app/build/reports/tests/test/index.html`

JaCoCo report:

- `server/app/build/reports/jacoco/test/html/index.html`

## Test results (30.11.2026)

- 22 new test methods added
- 85 tests in total
- 0 failed tests
- instruction coverage: 92%
- branch coverage: 80%
- line coverage: 91%
- method coverage: 89%
- class coverage: 100%

## Notes

- test data is stored in separate test databases
- Docker must be running to execute the MySQL tests
- the original password and session state are restored before each login test
- duplicate username handling differs between H2 and MySQL
- code coverage does not guarantee that all possible cases are tested

## Open points

- manual API testing
- tests for future lobby, tournament and shop endpoints
