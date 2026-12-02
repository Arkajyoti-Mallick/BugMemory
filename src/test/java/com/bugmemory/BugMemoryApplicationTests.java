package com.bugmemory;

import com.bugmemory.entity.ErrorRecord;
import com.bugmemory.service.TfIdfService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bugmemorytest;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class BugMemoryApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TfIdfService tfIdfService;

    private String loginAsDemo() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"demo\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    void healthAndRootPageArePublic() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void protectedEndpointsRejectUnauthenticatedAndInvalidJwt() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/dashboard")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerLoginAndProfileFlowWorks() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"email\":\"alice@example.com\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    @Test
    void errorCrudSolutionsSearchAndDashboardWorkEndToEnd() throws Exception {
        String token = loginAsDemo();

        String createBody = """
                {
                  "title": "RedisConnectionFailureException in cache layer",
                  "errorMessage": "Unable to connect to Redis at localhost:6379",
                  "stackTrace": "at org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory",
                  "language": "Java",
                  "framework": "Spring Boot",
                  "severity": "HIGH",
                  "tags": ["redis", "cache"]
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/errors")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("RedisConnectionFailureException in cache layer"))
                .andExpect(jsonPath("$.resolved").value(false))
                .andReturn();

        long errorId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/errors/" + errorId + "/occurrences")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occurrenceCount").value(2));

        MvcResult solResult = mockMvc.perform(post("/api/errors/" + errorId + "/solutions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Ensure Redis service is running on port 6379\",\"verified\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.solutions[0].description").value("Ensure Redis service is running on port 6379"))
                .andReturn();

        long solutionId = objectMapper.readTree(solResult.getResponse().getContentAsString())
                .get("solutions").get(0).get("id").asLong();

        mockMvc.perform(post("/api/errors/solutions/" + solutionId + "/upvote")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upvotes").value(1));

        mockMvc.perform(patch("/api/errors/solutions/" + solutionId + "/verify")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        mockMvc.perform(put("/api/errors/" + errorId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"RedisConnectionFailureException updated\",\"errorMessage\":\"Unable to connect to Redis at localhost:6379\",\"language\":\"Java\",\"severity\":\"CRITICAL\",\"tags\":[\"redis\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andExpect(jsonPath("$.tags[0]").value("redis"));

        mockMvc.perform(get("/api/search")
                        .param("query", "RedisConnectionFailureException localhost 6379")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatches").isNumber())
                .andExpect(jsonPath("$.results[0].error.id").value(errorId));

        mockMvc.perform(get("/api/search")
                        .param("query", "   ")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalErrors").isNumber())
                .andExpect(jsonPath("$.verifiedSolutions").isNumber());

        mockMvc.perform(delete("/api/errors/" + errorId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/errors/" + errorId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void tfIdfServiceRanksUnsavedRecordsWithoutIdCollision() {
        ErrorRecord first = new ErrorRecord();
        first.setTitle("NullPointerException in UserController");
        first.setErrorMessage("Cannot invoke getUsername because user is null");

        ErrorRecord second = new ErrorRecord();
        second.setTitle("OutOfMemoryError Java heap space");
        second.setErrorMessage("GC overhead limit exceeded");

        List<TfIdfService.ScoredError> ranked = tfIdfService.rankErrors(
                "NullPointerException user null",
                List.of(first, second),
                List.of(first, second),
                0.01,
                5
        );

        assertThat(ranked).hasSize(1);
        assertThat(ranked.get(0).getErrorRecord()).isSameAs(first);
    }
}
