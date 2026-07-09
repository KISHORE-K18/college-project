package com.deiconnect.integration;

import com.deiconnect.common.enums.Role;
import com.deiconnect.diversity.dto.DemographicProfileRequest;
import com.deiconnect.diversity.dto.GenerateSnapshotRequest;
import com.deiconnect.diversity.enums.ConsentStatus;
import com.deiconnect.diversity.enums.DemographicDimension;
import com.deiconnect.diversity.enums.DisclosureStatus;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import com.deiconnect.iam.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CriticalWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void cleanDatabase() {
        userRepository.deleteAll();
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String loginJson = """
                {
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andReturn();

        String responseContent = result.getResponse().getContentAsString();
        JsonNode jsonNode = objectMapper.readTree(responseContent);
        return jsonNode.get("token").asText();
    }

    @Test
    void shouldExecuteCriticalWorkflowSuccessfully() throws Exception {
        // 1. Seed Users in Database (Employee and DEI Manager)
        User employee = User.builder()
                .employeeId("EMP001")
                .name("John Employee")
                .email("john@deiconnect.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.EMPLOYEE)
                .status(UserStatus.ACTIVE)
                .build();

        User deiManager = User.builder()
                .employeeId("EMP_DEI")
                .name("Alice DEI Manager")
                .email("alice@deiconnect.com")
                .passwordHash(passwordEncoder.encode("password123"))
                .role(Role.DEI_MANAGER)
                .status(UserStatus.ACTIVE)
                .build();

        userRepository.save(employee);
        userRepository.save(deiManager);

        // 2. Login as Employee to get Token
        String employeeToken = loginAndGetToken("john@deiconnect.com", "password123");
        assertThat(employeeToken).isNotBlank();

        // 3. Create Demographic Profile as Employee
        DemographicProfileRequest profileRequest = new DemographicProfileRequest(
                "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED);

        mockMvc.perform(post("/api/demographic-profiles")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gender").value("Male"))
                .andExpect(jsonPath("$.consentStatus").value("CONSENTED"));

        // 4. Login as DEI Manager to get Token
        String deiToken = loginAndGetToken("alice@deiconnect.com", "password123");
        assertThat(deiToken).isNotBlank();

        // 5. Generate Snapshot as DEI Manager
        GenerateSnapshotRequest snapshotRequest = new GenerateSnapshotRequest(
                LocalDate.now(), null, null, DemographicDimension.GENDER);

        MvcResult snapshotResult = mockMvc.perform(post("/api/representation-snapshots/generate")
                        .header("Authorization", "Bearer " + deiToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(snapshotRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dimension").value("GENDER"))
                .andReturn();

        String snapshotResponse = snapshotResult.getResponse().getContentAsString();
        JsonNode resultNode = objectMapper.readTree(snapshotResponse);
        JsonNode producedList = resultNode.get("snapshots");

        // Since minimum group size is 1 by default in test properties, "Male" should be generated
        assertThat(producedList.size()).isGreaterThanOrEqualTo(1);
        long snapshotId = producedList.get(0).get("snapshotId").asLong();

        // 6. Publish Snapshot as DEI Manager
        mockMvc.perform(put("/api/representation-snapshots/" + snapshotId + "/publish")
                        .header("Authorization", "Bearer " + deiToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }
}
