package com.hireflow.copilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.common.security.JwtTokenProvider;
import com.hireflow.user.AccountStatus;
import com.hireflow.user.Role;
import com.hireflow.user.User;
import com.hireflow.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CopilotControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private String adminToken;

    @BeforeEach
    void setupAdmin() {
        String email = "copilot_admin@hireflow.test";
        User admin = userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setEmail(email);
            u.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
            u.setFirstName("Admin");
            u.setLastName("Copilot");
            u.setRole(Role.ADMIN);
            u.setAccountStatus(AccountStatus.ACTIVE);
            u.setEmailVerified(true);
            return userRepository.save(u);
        });
        adminToken = tokenProvider.generateAccessToken(admin);
    }

    @Test
    @DisplayName("Agentic evaluation trace, brief persistence, requisition drafting, and tenant boundaries")
    void testCopilotEvaluationAndTenantIsolation() throws Exception {
        long ts = System.currentTimeMillis();

        // 1. Register & approve Company A Recruiter
        String recAEmail = "rec_a_" + ts + "@acme.test";
        MvcResult recARes = mockMvc.perform(post("/api/v1/auth/register/recruiter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "email": "%s",
                                "password": "Password123!",
                                "firstName": "Alice",
                                "lastName": "Mercer",
                                "phoneNumber": "+1 555-1111",
                                "companyName": "Acme AI %d",
                                "companyWebsite": "https://acme%d.test",
                                "industry": "Software",
                                "companySize": "50-200",
                                "headquartersLocation": "Austin, TX"
                            }
                        """.formatted(recAEmail, ts, ts)))
                .andExpect(status().isOk())
                .andReturn();

        String recAToken = objectMapper.readTree(recARes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
        String companyAId = objectMapper.readTree(recARes.getResponse().getContentAsString())
                .path("data").path("company").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/companies/" + companyAId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 2. Test Requisition Brief Drafting
        mockMvc.perform(post("/api/v1/recruiter/copilot/jobs/draft")
                        .header("Authorization", "Bearer " + recAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "title": "Senior Backend Systems Engineer",
                                "department": "Platform",
                                "location": "Remote",
                                "workplaceType": "REMOTE",
                                "employmentType": "FULL_TIME",
                                "focusKeywords": "Java, Spring Boot, PostgreSQL"
                            }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").isNotEmpty())
                .andExpect(jsonPath("$.data.responsibilities").isNotEmpty())
                .andExpect(jsonPath("$.data.requiredQualifications").isNotEmpty())
                .andExpect(jsonPath("$.data.suggestedSkills", hasItem("Java")));

        // 3. Create & publish job for Company A
        MvcResult jobRes = mockMvc.perform(post("/api/v1/recruiter/jobs")
                        .header("Authorization", "Bearer " + recAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "title": "Backend Java Developer",
                                "description": "Build Spring Boot APIs backed by PostgreSQL and Docker.",
                                "requiredQualifications": "Experience with Java, Spring Boot, REST APIs.",
                                "employmentType": "FULL_TIME",
                                "workplaceType": "REMOTE",
                                "location": "Remote",
                                "experienceMin": 1
                            }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        String jobId = objectMapper.readTree(jobRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/recruiter/jobs/" + jobId + "/publish")
                        .header("Authorization", "Bearer " + recAToken))
                .andExpect(status().isOk());

        // 4. Register Candidate, upload resume, add skill, apply
        String candEmail = "cand_" + ts + "@mail.test";
        MvcResult candRes = mockMvc.perform(post("/api/v1/auth/register/candidate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "email": "%s",
                                "password": "Password123!",
                                "firstName": "Elena",
                                "lastName": "Rostova",
                                "phoneNumber": "+1 555-2222"
                            }
                        """.formatted(candEmail)))
                .andExpect(status().isOk())
                .andReturn();

        String candToken = objectMapper.readTree(candRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        mockMvc.perform(post("/api/v1/candidate/skills")
                        .header("Authorization", "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillName\": \"Java\", \"yearsOfExperience\": 3.0}"))
                .andExpect(status().isOk());

        byte[] pdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile resume = new MockMultipartFile("file", "Elena_CV.pdf", "application/pdf", pdfBytes);
        mockMvc.perform(multipart("/api/v1/candidate/resume")
                        .file(resume)
                        .header("Authorization", "Bearer " + candToken))
                .andExpect(status().isOk());

        MvcResult applyRes = mockMvc.perform(post("/api/v1/candidate/jobs/" + jobId + "/apply")
                        .header("Authorization", "Bearer " + candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"coverLetter\": \"Built resilient Java and Spring Boot services for 3 years.\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String appId = objectMapper.readTree(applyRes.getResponse().getContentAsString())
                .path("data").path("id").asText();

        // 5. Candidate RBAC blocked from copilot endpoints
        mockMvc.perform(post("/api/v1/recruiter/copilot/applications/" + appId + "/evaluate")
                        .header("Authorization", "Bearer " + candToken))
                .andExpect(status().isForbidden());

        // 6. Company A Recruiter executes agentic evaluation
        mockMvc.perform(post("/api/v1/recruiter/copilot/applications/" + appId + "/evaluate")
                        .header("Authorization", "Bearer " + recAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fitScore", allOf(greaterThanOrEqualTo(0), lessThanOrEqualTo(100))))
                .andExpect(jsonPath("$.data.executionMode").value("DETERMINISTIC_AGENT"))
                .andExpect(jsonPath("$.data.executiveSummary").isNotEmpty())
                .andExpect(jsonPath("$.data.matchedStrengths", not(empty())))
                .andExpect(jsonPath("$.data.interviewQuestions", hasSize(3)))
                .andExpect(jsonPath("$.data.toolTrace", hasSize(5)))
                .andExpect(jsonPath("$.data.toolTrace[0].toolName").value("load_job_specification"))
                .andExpect(jsonPath("$.data.toolTrace[4].toolName").value("validate_governance_guardrails"));

        // 7. Persisted evaluation brief retrievable via GET
        mockMvc.perform(get("/api/v1/recruiter/copilot/applications/" + appId)
                        .header("Authorization", "Bearer " + recAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicationId").value(appId))
                .andExpect(jsonPath("$.data.toolTrace", hasSize(5)));

        // 8. Register Company B Recruiter & verify cross-tenant isolation
        String recBEmail = "rec_b_" + ts + "@beta.test";
        MvcResult recBRes = mockMvc.perform(post("/api/v1/auth/register/recruiter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "email": "%s",
                                "password": "Password123!",
                                "firstName": "Bob",
                                "lastName": "Stone",
                                "phoneNumber": "+1 555-3333",
                                "companyName": "Beta Corp %d",
                                "companyWebsite": "https://beta%d.test",
                                "industry": "Software",
                                "companySize": "10-50",
                                "headquartersLocation": "NYC"
                            }
                        """.formatted(recBEmail, ts, ts)))
                .andExpect(status().isOk())
                .andReturn();

        String recBToken = objectMapper.readTree(recBRes.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        mockMvc.perform(post("/api/v1/recruiter/copilot/applications/" + appId + "/evaluate")
                        .header("Authorization", "Bearer " + recBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/recruiter/copilot/applications/" + appId)
                        .header("Authorization", "Bearer " + recBToken))
                .andExpect(status().isNotFound());
    }
}
