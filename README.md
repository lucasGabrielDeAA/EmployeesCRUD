# Employee Service (`com.technus.employee`)

API REST construída com **Java 21** e **Spring Boot 4.2.0**, estruturada com arquitetura em camadas (SOLID), persistência híbrida (**PostgreSQL + MongoDB**), segurança stateless (**JWT + RBAC**), processamento em lote (**Spring Batch 6**) e mensageria orientada a eventos (**Apache Kafka**).

---

## Arquitetura

```mermaid
flowchart LR
    Client["Postman / Cliente HTTP"] -->|"JWT Bearer + REST (:8080)"| API["employee-service"]
    API -->|"JPA + Flyway"| PG["PostgreSQL 16 (employeedb)"]
    API -->|"Spring Data MongoDB"| MG["MongoDB 7 (employee_audit)"]
    CSV["employees.csv"] -->|"Spring Batch 6 (Chunk + Skip)"| API
    API -->|"AFTER_COMMIT: employee.created"| KF["Apache Kafka 3.8.1 (KRaft)"]
    KF -->|"Consume + Retry/DLT"| NOTIF["notification-service (:8081)"]
```

### Camadas e Responsabilidades

| Pacote | Responsabilidade |
| :--- | :--- |
| `controller` | Contratos HTTP (`AuthController`, `EmployeeController`, `EmployeeImportController`) com validação `@Valid`. |
| `service` | Regras de negócio, controle transacional (`@Transactional`), auditoria no MongoDB e disparo de eventos. |
| `repository` | Persistência relacional (`JpaRepository`) e NoSQL (`MongoRepository`). |
| `entity` / `document` | Entidades JPA (`Employee`, `AppUser`, `Role`) e documento MongoDB (`EmployeeAuditLog`). |
| `dto` / `mapper` | Contratos imutáveis com Java `record` desacoplados das entidades. |
| `security` / `config` | Autenticação JWT stateless (`JwtService`, `JwtAuthenticationFilter`, `SecurityConfig`). |
| `batch` | Job `importEmployeesJob` (`FlatFileItemReader` → `EmployeeCsvProcessor` → `ItemWriter` + `EmployeeSkipListener`). |
| `messaging` / `event` | Publicação assíncrona no Kafka após commit (`EmployeeEventPublisher`, `EmployeeCreatedEvent`). |
| `exception` | Tratamento global (`@RestControllerAdvice`) retornando `ProblemDetail` (RFC 7807). |

---

## Integração com `notification-service`

> **Importante:** Para o funcionamento completo do fluxo de criação de funcionários (`POST /employees`), o microserviço irmão **[`notification-service`](https://github.com/lucasGabrielDeAA/EmployeesNotificationService/README.md)** (`http://localhost:8081`) **deve estar em execução** junto com este projeto.

- Ao criar um funcionário em `POST /employees`, o `employee-service` persiste no PostgreSQL, grava o log `CREATE` no MongoDB e publica `EmployeeCreatedEvent` no tópico Kafka `employee.created` (`TransactionPhase.AFTER_COMMIT`).
- O `notification-service` consome esse tópico, garante idempotência por `eventId`, registra a notificação (`SENT` ou `FAILED_DLT` após retries) e a expõe em `GET http://localhost:8081/notifications`.
- Por ser assíncrono via Kafka, o `POST /employees` continua respondendo `201 Created` mesmo se o consumidor estiver temporariamente offline, mas os eventos só serão processados quando o `notification-service` estiver rodando.

---

## Pré-requisitos

- **Java 21 LTS** (`JAVA_HOME` apontando para JDK 21)
- **Docker** com Docker Compose (Docker Desktop ou Colima)

---

## Como Executar

### 1. Configurar variáveis de ambiente e volumes reais

```bash
cp .env.example .env
chmod 600 .env
# Edite .env e defina senhas fortes para POSTGRES_PASSWORD e MONGO_PASSWORD

mkdir -p docker/data/postgres docker/data/mongo docker/data/mongo-config docker/data/kafka
```

### 2. Subir PostgreSQL, MongoDB e Apache Kafka via Docker

```bash
docker compose up -d
docker compose ps
```

- Os bancos usam bind mounts locais em `./docker/data/`, rede isolada (`employee_net`), portas restritas a `127.0.0.1` e autenticação obrigatória via `.env`.

### 3. Executar o `employee-service` (porta `8080`)

```bash
./mvnw spring-boot:run
```

As migrations Flyway (`V1`, `V2`, `V3`) são aplicadas automaticamente na inicialização.

### 4. Executar o `notification-service` (porta `8081`)

Em um **segundo terminal**, inicie o microserviço consumidor para habilitar o fluxo completo de notificações:

```bash
cd ../notification-service
../employee/mvnw spring-boot:run
```

---

## Endpoints Principais

| Método | Rota | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/register` | Público | Registra usuário (`ROLE_USER` ou `ROLE_ADMIN`). |
| `POST` | `/auth/login` | Público | Autentica e retorna JWT Bearer Token. |
| `GET` | `/employees` | `USER`, `ADMIN` | Lista todos os funcionários. |
| `GET` | `/employees/{id}` | `USER`, `ADMIN` | Busca funcionário por ID (`200` ou `404`). |
| `POST` | `/employees` | `ADMIN` | Cria funcionário (`201` + `Location`), audita no Mongo e publica no Kafka. |
| `PUT` | `/employees/{id}` | `ADMIN` | Atualiza funcionário e registra `UPDATE` no Mongo. |
| `DELETE` | `/employees/{id}` | `ADMIN` | Remove funcionário (`204`) e registra `DELETE` no Mongo. |
| `POST` | `/employees/import` | `ADMIN` | Dispara job Spring Batch (`employees.csv` padrão ou upload `multipart/form-data`). |
| `GET` | `:8081/notifications` | `notification-service` | Lista notificações processadas do Kafka. |

### Coleção Postman

Importe `postman/employee.postman_collection.json` no Postman. Os requests de login salvam automaticamente `{{authToken}}` (`ADMIN`) e `{{userToken}}` (`USER`).

---

## Testes Automatizados e Cobertura

```bash
./testing/run_all_test_scripts.sh
```

- Executa testes unitários (JUnit + Mockito + AssertJ), WebMvc Slice (`@WebMvcTest` + Spring Security), Spring Batch (`EmployeeImportJobTest`) e integração ponta a ponta com **Testcontainers** (PostgreSQL, MongoDB e Kafka reais).
- Valida o gate mínimo de **80% de cobertura de linhas** via **JaCoCo** (relatório em `target/site/jacoco/index.html`).
- **Nota macOS + Colima:** o script já configura `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock` automaticamente quando detecta o socket do Colima.
