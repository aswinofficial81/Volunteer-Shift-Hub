package edu.sst.volunteershifthub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:profile_api_test;DB_CLOSE_DELAY=-1")
class OrganizerProfileApiIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private VolunteerShiftRepository volunteerShiftRepository;

    @Autowired
    private OrganizerProfileRepository organizerProfileRepository;

    @BeforeEach
    void cleanDatabase() {
        volunteerShiftRepository.deleteAll();
        organizerProfileRepository.deleteAll();
    }

    private long createSampleProfile() throws Exception {
        String body = """
                {
                  "organizationName": "River Cleanup Collective",
                  "email": "river-team@example.test",
                  "mission": "Organizes riverside cleanups",
                  "tags": ["environment"]
                }
                """;
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.organizationName", is("River Cleanup Collective")))
                .andExpect(jsonPath("$.email", is("river-team@example.test")))
                .andExpect(jsonPath("$.mission", is("Organizes riverside cleanups")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("environment")))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    @Test
    void createGetListAndDuplicateEmailConflict() throws Exception {
        long id = createSampleProfile();

        // Duplicate email (case-insensitive) -> 409
        String duplicateBody = """
                {
                  "organizationName": "Another Org",
                  "email": "RIVER-TEAM@EXAMPLE.TEST",
                  "mission": "Duplicate email check",
                  "tags": ["water"]
                }
                """;
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateBody))
                .andExpect(status().isConflict());

        // Get all -> 200
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) id)));

        // Get by ID -> 200
        mockMvc.perform(get("/api/profiles/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationName", is("River Cleanup Collective")));

        // Get missing ID -> 404
        mockMvc.perform(get("/api/profiles/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void createValidationFailuresReturn400() throws Exception {
        String invalidBody = """
                {
                  "organizationName": " ",
                  "email": "not-an-email",
                  "mission": "",
                  "tags": [""]
                }
                """;
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void putReplacesAllEditableFieldsWhilePreservingId() throws Exception {
        long id = createSampleProfile();

        String replaceBody = """
                {
                  "organizationName": "River & Bay Collective",
                  "email": "bay-team@example.test",
                  "mission": "Coastal and riverside restoration",
                  "tags": ["water", "conservation"]
                }
                """;
        mockMvc.perform(put("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) id)))
                .andExpect(jsonPath("$.organizationName", is("River & Bay Collective")))
                .andExpect(jsonPath("$.email", is("bay-team@example.test")))
                .andExpect(jsonPath("$.mission", is("Coastal and riverside restoration")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("water", "conservation")));

        // Missing ID -> 404
        mockMvc.perform(put("/api/profiles/{id}", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchUpdatesOnlyNonNullFieldsAndPreservesNullOrOmittedFieldsAndId() throws Exception {
        long id = createSampleProfile();

        String patchBody = """
                {
                  "organizationName": null,
                  "mission": "Updated riverside cleanup mission"
                }
                """;
        mockMvc.perform(patch("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) id)))
                .andExpect(jsonPath("$.organizationName", is("River Cleanup Collective")))
                .andExpect(jsonPath("$.email", is("river-team@example.test")))
                .andExpect(jsonPath("$.mission", is("Updated riverside cleanup mission")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("environment")));

        // Blank non-null field -> 400
        mockMvc.perform(patch("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mission\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // Missing ID -> 404
        mockMvc.perform(patch("/api/profiles/{id}", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mission\":\"Valid\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchAndPutRejectEmailBelongingToAnotherProfile() throws Exception {
        long firstId = createSampleProfile();
        String secondBody = """
                {
                  "organizationName": "Park Friends",
                  "email": "parks@example.test",
                  "mission": "Park stewardship",
                  "tags": ["parks"]
                }
                """;
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondBody))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/profiles/{id}", firstId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"PARKS@EXAMPLE.TEST\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void searchByTagIsCaseInsensitiveAndReturnsEmptyListWhenNoMatch() throws Exception {
        createSampleProfile();

        mockMvc.perform(get("/api/profiles/search").param("tag", "EnViRoNmEnT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].organizationName", is("River Cleanup Collective")));

        mockMvc.perform(get("/api/profiles/search").param("tag", "nonexistent-tag"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
