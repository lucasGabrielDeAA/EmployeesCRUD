package com.technus.employee.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.technus.employee.TestcontainersConfiguration;
import com.technus.employee.document.EmployeeAuditLog;
import com.technus.employee.repository.AppUserRepository;
import com.technus.employee.repository.EmployeeAuditRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class EmployeeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private EmployeeAuditRepository auditRepository;

    @BeforeEach
    void cleanState() {
        auditRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fullAuthCrudAndMongoAuditFlowShouldWorkEndToEnd() throws Exception {
        // 1. Registrar ADMIN e USER no PostgreSQL real (Flyway V3)
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin123\",\"role\":\"ROLE_ADMIN\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"viewer\",\"password\":\"viewer123\",\"role\":\"ROLE_USER\"}"))
                .andExpect(status().isCreated());

        // 2. Login e extração dos JWTs reais
        String adminToken = loginAndExtractToken("admin", "admin123");
        String userToken = loginAndExtractToken("viewer", "viewer123");

        // 3. USER consegue listar seed do Flyway V2, mas recebe 403 ao tentar criar
        mockMvc.perform(get("/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$[*].email", hasItem("joselito_sn@gmail.com")));

        mockMvc.perform(post("/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Silva\",\"email\":\"ana@company.com\"}"))
                .andExpect(status().isForbidden());

        // 4. ADMIN cria funcionário -> 201 + Location + persistência Postgres + log CREATE no MongoDB
        String createdJson = mockMvc.perform(post("/employees")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Silva\",\"email\":\"ana.it@company.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.email").value("ana.it@company.com"))
                .andReturn().getResponse().getContentAsString();

        Integer createdId = JsonPath.read(createdJson, "$.id");

        // 5. GET por ID
        mockMvc.perform(get("/employees/" + createdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ana"));

        // 6. PUT atualização -> 200 + log UPDATE no MongoDB
        mockMvc.perform(put("/employees/" + createdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Ana\",\"lastName\":\"Souza\",\"email\":\"ana.souza@company.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Souza"));

        // 7. DELETE -> 204 + 404 na consulta seguinte + log DELETE no MongoDB
        mockMvc.perform(delete("/employees/" + createdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/employees/" + createdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // 8. Validar auditoria completa gravada no MongoDB real
        List<EmployeeAuditLog> logs = auditRepository.findAll();
        assertThat(logs)
                .extracting(EmployeeAuditLog::action)
                .containsExactlyInAnyOrder("CREATE", "UPDATE", "DELETE");

        // 9. Disparar Spring Batch via POST /employees/import como ADMIN
        mockMvc.perform(post("/employees/import")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.writeCount").value(3))
                .andExpect(jsonPath("$.skipCount").value(1));
    }

    private String loginAndExtractToken(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }
}
