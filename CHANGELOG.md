# Changelog

## [0.0.1-SNAPSHOT] - 2026-12-09T17:28:00-03:00
### Changed
- `.gitignore` (`employee`): adicionados `.env.*` (`!.env.example`), `*.log`, chaves/certificados (`*.pem`, `*.key`, `*.p12`, `*.jks`), `cursor_log.md` e `.DS_Store`.
- `../notification-service/.gitignore`: criado arquivo `.gitignore` cobrindo `target/`, IDEs, segredos/chaves, logs e `.DS_Store`.

## [0.0.1-SNAPSHOT] - 2026-12-09T17:17:13-03:00
### Added
- `README.md` (`employee`) e `../notification-service/README.md`: documentação completa da arquitetura (diagramas Mermaid, camadas, endpoints, Docker, testes/JaCoCo) e instruções de execução conjunta destacando a dependência operacional do `notification-service` (`:8081`) para o fluxo Kafka de `POST /employees`.

## [0.0.1-SNAPSHOT] - 2026-12-09T17:11:53-03:00
### Fixed
- `notification-service/src/main/resources/application.yml`: adicionado `uuidRepresentation=standard` na URI do MongoDB para corrigir `CodecConfigurationException: The uuidRepresentation has not been specified, so the UUID cannot be encoded` ao consultar/salvar `NotificationLog.eventId` (`UUID`).
- `notification-service/.../EmployeeCreatedConsumer.java`: adicionado `try/catch` em `handleDlt` para impedir loop infinito de republicação no tópico `employee.created-dlt` em caso de falha de persistência.

## [0.0.1-SNAPSHOT] - 2026-12-09T17:07:34-03:00
### Added
- `messaging/EmployeeEventPublisher.java`: adicionado log assíncrono (`whenComplete`) de sucesso (`partition`/`offset`) e erro na publicação para `employee.created` para diagnosticar falhas silenciosas no producer Kafka.

## [0.0.1-SNAPSHOT] - 2026-12-09T17:00:38-03:00
### Fixed
- `application.yml`, `application-test.yml` e `notification-service/src/main/resources/application.yml`: migrada propriedade `spring.data.mongodb.uri` → `spring.mongodb.uri` (padrão Spring Boot 4.x), corrigindo `MongoCommandException: error 13 (Unauthorized): Command insert requires authentication`.
- **Decisão**: Usar o prefixo nativo `spring.mongodb.uri` do Spring Boot 4 para que as credenciais do `.env` e `?authSource=admin` sejam aplicadas pelo `MongoClient`.

## [0.0.1-SNAPSHOT] - 2026-12-09T16:46:56-03:00
### Changed
- `postman/employee.postman_collection.json`: coleção atualizada com todas as novas rotas organizadas em 4 pastas (`1. Auth` com registro e login de usuários existentes + teste negativo de credenciais inválidas, `2. Employees` com Bearer JWT e teste RBAC `403`, `3. Batch Import` default + multipart upload, `4. Notifications` em `:8081`).
- **Decisão**: Guardar credenciais de usuários existentes (`adminUsername`/`adminPassword`, `userUsername`/`userPassword`) e tokens (`authToken`, `userToken`) como variáveis da coleção para execução encadeada no Postman Runner.

## [0.0.1-SNAPSHOT] - 2026-12-09T16:42:53-03:00
### Fixed
- `batch/EmployeeImportJobConfig.java`: substituído `JpaItemWriter` por `ItemWriter<Employee>` delegando para `EmployeeRepository::saveAll` para corrigir `jakarta.persistence.TransactionRequiredException: No active transaction` no `ChunkOrientedStep` do Spring Batch 6.1 + Hibernate 7.
- **Decisão**: Delegar escrita em lote ao `EmployeeRepository.saveAll(...)` (`@Transactional` no `SimpleJpaRepository`) garante contexto transacional JPA válido mesmo com `faultTolerant().skip(...)` no `ChunkOrientedStep`.

## [0.0.1-SNAPSHOT] - 2026-12-09T16:38:24-03:00
### Fixed
- **Flyway migrations (macOS case-sensitivity)**: criadas `V2__seed_employees.sql` e `V3__create_app_users_table.sql` com prefixo `V` maiúsculo para corrigir erro `Schema validation: missing table [app_users]` (Flyway ignorava os arquivos com `v` minúsculo `v2__seed_initial_employees.sql` e `v3__create_users_table.sql`).
- `EmployeeIntegrationTest`: adicionada validação ponta a ponta de `POST /employees/import` (Spring Batch + `ROLE_ADMIN`) para cobertura completa no gate JaCoCo.
- **Decisão**: Criar novos arquivos com prefixo `V` maiúsculo (evitando que o APFS case-insensitive preserve o nome minúsculo ao sobrescrever) e orientar remoção dos 2 arquivos antigos com `v` minúsculo.

## [0.0.1-SNAPSHOT] - 2026-12-09T16:31:18-03:00
### Fixed
- **Testcontainers + Colima (macOS)**: configurado `docker.socket.override=/var/run/docker.sock` em `~/.testcontainers.properties` e detecção condicional de socket Colima em `testing/run_all_test_scripts.sh` para corrigir falha de inicialização do `testcontainers/ryuk` (`mkdir /Users/technus/.colima/default/docker.sock: operation not supported`).
- **Decisão**: Isolar o override de socket no ambiente local (`~/.testcontainers.properties`) e de forma condicional no script de testes, mantendo `pom.xml` portável para Linux/CI.

## [0.0.1-SNAPSHOT] - 2026-12-09T16:16:25-03:00
### Added & Fixed
- **Fase 5 (Spring Batch 6 — CSV → PostgreSQL + MongoDB Skip Audit)**:
  - Criados `InvalidEmployeeCsvException`, `EmployeeSkipListener`, `EmployeeImportJobConfig`, `BatchImportResponse`, `EmployeeImportController` (`POST /employees/import`, `ROLE_ADMIN`) e `EmployeeImportJobTest`.
  - Corrigido `EmployeeCsvProcessor` (criação da exceção ausente + `@StepScope` para isolar `seenInBatch` por execução).
- **Fase 6 (Apache Kafka + Microserviço `notification-service`)**:
  - `docker-compose.yml`: adicionado Kafka 3.8.1 (KRaft, `127.0.0.1:9092`, bind mount `./docker/data/kafka`, rede `employee_net`).
  - `employee-service`: adicionados `spring-boot-starter-kafka`, `JacksonJsonSerializer`, `EmployeeCreatedEvent`, `EmployeeEventPublisher` (`@TransactionalEventListener(AFTER_COMMIT)`) e `KafkaContainer` em `TestcontainersConfiguration`.
  - Novo microserviço `/Users/technus/code/notification-service` (`:8081`): consumer Kafka (`JacksonJsonDeserializer`), `@RetryableTopic` + `@BackOff` + DLT (`employee.created-dlt`), idempotência por `eventId` no MongoDB, `GET /notifications` e testes unitários.
- **Decisão**: Adotar APIs nativas do Spring Batch 6 (`JobOperator.start`, `org.springframework.batch.core.job.*`, `org.springframework.batch.infrastructure.item.*`) e Spring Kafka 4 (`JacksonJsonSerializer`/`JacksonJsonDeserializer`, `@BackOff` com `backOff`).

## [0.0.1-SNAPSHOT] - 2026-12-09T16:10:57-03:00
### Added
- **Fase 4 (Testes Automatizados — sem passo 4.3)**:
  - Infra de testes: `TestcontainersConfiguration` (`@ServiceConnection` para PostgreSQL 16 + MongoDB 7), `src/test/resources/application-test.yml` e atualização de `EmployeeApplicationTests`.
  - Unitários: `EmployeeServiceImplTest`, `JwtServiceTest`, `AppUserDetailsServiceTest` (JUnit + Mockito + AssertJ).
  - Web Slice (`@WebMvcTest` + `MockMvc` + Spring Security): `EmployeeControllerTest` e `AuthControllerTest` (validação `400`, auth `401`/`403`, `404`, `409`, `201`, `204` e filtro JWT).
  - Integração E2E: `EmployeeIntegrationTest` validando Flyway, auth JWT, CRUD no PostgreSQL real e auditoria (`CREATE`, `UPDATE`, `DELETE`) no MongoDB real.
- **Decisão**: Compartilhar containers via `@TestConfiguration` + `@ServiceConnection` e usar `JsonPath` nos testes de integração para compatibilidade direta com Spring Boot 4.2.0 / Testcontainers 2.0.5 sem depender de `.env` local.

## [0.0.1-SNAPSHOT] - 2026-12-09T16:04:41-03:00
### Fixed
- `pom.xml`: atualizados os `artifactId` do Testcontainers (`junit-jupiter`, `postgresql`, `mongodb` → `testcontainers-junit-jupiter`, `testcontainers-postgresql`, `testcontainers-mongodb`) para compatibilidade com o `testcontainers-bom:2.0.5` gerenciado pelo Spring Boot `4.2.0`.
- **Decisão**: Seguir a convenção de nomenclatura do Testcontainers 2.x para manter o gerenciamento de versões herdado do `spring-boot-starter-parent`.

## [0.0.1-SNAPSHOT] - 2026-12-09T15:34:03-03:00
### Fixed
- `service/impl/EmployeeServiceImpl.java`: injetado `EmployeeAuditRepository` no construtor (estava ausente causando erro em `auditRepository.save`), adicionados `@Transactional` em escritas / `@Transactional(readOnly = true)` em leituras e auditoria MongoDB em `UPDATE` e `DELETE`.
- **Decisão**: Manter auditoria consistente em todas as mutações CRUD (`CREATE`, `UPDATE`, `DELETE`) com demarcação transacional explícita.

## [0.0.1-SNAPSHOT] - 2026-12-09T15:14:27-03:00
### Fixed
- `entity/Employee.java`: adicionados construtores (`Employee()` exigido pelo JPA e `Employee(Long, String, String, String)`) e getters/setters que causavam erros de compilação em `EmployeeMapper`, `EmployeeServiceImpl` e `EmployeeDAO`.
- `service/impl/EmployeeServiceImpl.java`: ajustadas chamadas `existsByEmail` → `existsByEmailIgnoreCase` conforme assinatura de `EmployeeRepository`.
- `dao/EmployeeDAO.java`: corrigido tipo do parâmetro `getEmployeeById(Integer id)` → `Long id` para evitar comparação `Long.equals(Integer)` sempre falsa.
- **Decisão**: Corrigir a causa raiz na entidade `Employee` e alinhar o contrato com `JpaRepository` sem alterar desnecessariamente `EmployeeMapper`.

## [0.0.1-SNAPSHOT] - 2026-12-09T00:16:21-03:00
### Changed
- `postman/employee.postman_collection.json`: adicionadas rotas `PUT /employees/:id` e `DELETE /employees/:id` com scripts `pm.test` e exemplos de resposta (`200`, `204`, `404`, `409`), além de alinhar `GET /employees` (array `List<EmployeeResponse>`) e `POST /employees` (corpo `EmployeeResponse`) com o `EmployeeController` refatorado na Fase 1.
- **Decisão**: Manter a coleção 100% espelhada ao contrato atual do controller (incluindo respostas `ProblemDetail` RFC 7807).

## [0.0.1-SNAPSHOT] - 2026-12-08T23:38:26-03:00
### Changed
- **Fase 0 (`com.technus.document` → `com.technus.employee`)**:
  - Pacotes e classes principais renomeados (`EmployeeApplication`, `EmployeeApplicationTests`).
  - `pom.xml` (`artifactId=employee`), `application.properties` (`spring.application.name=employee`) e `postman/employee.postman_collection.json` atualizados.
  - Diretório raiz renomeado de `/Users/technus/code/document` para `/Users/technus/code/employee` (D2 = B), mantendo Java 21 + Spring Boot 4.2.0 (D1 = A).
- **Decisão**: Alinhar nomenclatura de domínio (`employee`) em pacotes, build, Postman e diretório raiz antes de iniciar camadas SOLID, persistência, segurança, batch e mensageria.

## [0.0.1-SNAPSHOT] - 2026-12-08T23:21:14-03:00
### Added
- `postman/document.postman_collection.json`: Postman Collection v2.1 cobrindo exclusivamente as 3 rotas existentes em `EmployeeController` (`GET /employees`, `GET /employees/{id}`, `POST /employees`), com variáveis (`baseUrl`, `employeeId`), scripts `pm.test` e exemplos de resposta (`200`, `404`, `201`).
- **Decisão**: Schema v2.1 com variáveis embutidas e exemplos de status/erro dentro da própria rota `:id` para manter o arquivo autocontido sem criar rotas extras além do controller.
