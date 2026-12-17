# FleetMaster – Team Conventions

Short rules so our code looks like one person wrote it.

## 1. Run the full system

```bash
docker compose up --build -d     # start db + api + client
docker compose ps                # all containers must be "Up" / "healthy"
docker compose logs -f api       # follow API logs
docker compose down              # stop
docker compose down -v           # stop + wipe the database (after new migrations)
```

| Service | URL |
|---|---|
| React client | http://localhost:3000 |
| API | http://localhost:8081 |
| Swagger UI | http://localhost:8081/swagger-ui/index.html |
| MySQL (from host) | localhost:3307 |
| phpMyAdmin (NHL Stenden env) | http://localhost:8080 |

Run the tests before every push:

```bash
cd api
./mvnw test        # must end with BUILD SUCCESS
```

## 2. Git workflow

- `main` is always working. **No direct pushes to `main`.**
- One branch per feature, from the latest `main`:
    - `feature/<short-name>` (example: `feature/fleet-service`)
    - `fix/<short-name>` for bug fixes
- Pull `main` into your branch often:
  `git fetch && git merge origin/main`

### Commit messages

```
FLEET-51: unit tests for MaintenanceServiceImpl (6 tests)
```

- Start with the **Jira key**, then a short description of *what* changed.
- One logical change per commit. No "fix", "update" or "wip" messages.

## 3. Pull requests

- Title: `FLEET-49..52: Fleet service, controller, tests`
- Open as **Draft** while you work; mark **Ready for review** when done.
- Description: a checklist of Jira tickets + notes for the team (new migrations, methods others can use).
- Before **Ready for review**:
    - [ ] `./mvnw test` is green
    - [ ] `docker compose up --build` starts without errors
    - [ ] Branch is up to date with `main`
    - [ ] No commented-out code, no `System.out.println`
- At least **1 teammate approves** before merging.
- Merge with a merge commit, then delete the branch.

## 4. Java code style

- Package by domain: `account`, `billing`, `fleet`, `order`, `common`.
  Inside a domain: `controller`, `service`, `repository`, `entity`, `dto`.
- Service = interface + `...Impl` (`VehicleService` / `VehicleServiceImpl`).
- Constructor injection only (no `@Autowired` on fields).
- Braces on a new line; use `this.` for fields.
- Controllers stay thin: business rules live in the service.
- Request/response bodies are **DTOs (records)**, never entities.
- `companyId` always comes from the **JWT**, never from the request body.

## 5. API rules (shared)

- Every endpoint supports **JSON and XML** (`Accept` header).
- Lists are **paged** and return `PageResponse`.
- Errors go through `GlobalExceptionHandler`. Throw:

| Exception | HTTP |
|---|---|
| `BadRequestException` | 400 |
| `NotFoundException` | 404 (also for another company's data) |
| `ConflictException` | 409 (e.g. licence limit full) |
| Spring Security | 401 / 403 (JSON body) |

- Every endpoint is documented in the **OpenAPI file** (Swagger).

## 6. Database (Flyway)

Migrations live in `api/src/main/resources/db/migration`.

- Never edit a migration that is already on `main`; add a new one.
- File name: `V<number>__<what>.sql` (two underscores).
- Each domain has its own number range, so we never clash:

| Range | Domain |
|---|---|
| `V1`–`V99` | Base tables + reference data |
| `V100`–`V199` | Accounts & Security |
| `V200`–`V299` | Fleet |
| `V300`–`V399` | Orders & Routes |
| `V400`–`V499` | Licences & Billing |

- `database/init/` runs only once, when MySQL starts with an empty volume
  (database roles and users). It is not Flyway.
- After pulling new migrations: `docker compose down -v` once.

## 7. Tests

- Class name: `<ClassName>Tests`, in the **same package** under `src/test/java`.
- Service tests: JUnit 5 + Mockito, no database.
- Controller tests: MockMvc, check status codes, roles and JSON/XML.
- Test name: `method_situation_expectedResult`
  (example: `add_failedInspection_setsVehicleOutOfService`).
- Each business rule has at least one test.