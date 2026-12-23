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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

    private long createProfile(String name, String email, String mission, String tagsJson) throws Exception {
        String body = """
                {
                  "organizationName": "%s",
                  "email": "%s",
                  "mission": "%s",
                  "tags": %s
                }
                """.formatted(name, email, mission, tagsJson);
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    private long createSampleProfile() throws Exception {
        return createProfile(
                "River Cleanup Collective",
                "river-team@example.test",
                "Organizes riverside cleanups",
                "[\"environment\"]"
        );
    }

    @Test
    void createGetListPaginatedAndDuplicateEmailConflict() throws Exception {
        // Empty collection pagination
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page", is(0)))
                .andExpect(jsonPath("$.size", is(10)))
                .andExpect(jsonPath("$.totalElements", is(0)))
                .andExpect(jsonPath("$.totalPages", is(0)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(true)));

        long id1 = createSampleProfile();
        createProfile("Park Friends", "parks@example.test", "Maintains neighborhood parks", "[\"parks\"]");

        // Duplicate email (case-insensitive) -> 409 ErrorResponse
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
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.path", is("/api/profiles")))
                .andExpect(jsonPath("$.message", notNullValue()))
                .andExpect(jsonPath("$.errors").isMap());

        // Paginated GET /api/profiles?page=0&size=1
        mockMvc.perform(get("/api/profiles").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id", is((int) id1)))
                .andExpect(jsonPath("$.page", is(0)))
                .andExpect(jsonPath("$.size", is(1)))
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(false)));

        // Out-of-range page preserves totalElements/totalPages
        mockMvc.perform(get("/api/profiles").param("page", "5").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page", is(5)))
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andExpect(jsonPath("$.first", is(false)))
                .andExpect(jsonPath("$.last", is(true)));

        // Get by ID -> 200
        mockMvc.perform(get("/api/profiles/{id}", id1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationName", is("River Cleanup Collective")));

        // Get missing ID -> 404 ErrorResponse
        mockMvc.perform(get("/api/profiles/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.path", is("/api/profiles/999999")));
    }

    @Test
    void validationRulesForPostAndPutReturn400ErrorResponse() throws Exception {
        // Trimmed length / email / tags size violations
        String invalidBody = """
                {
                  "organizationName": " A ",
                  "email": "not-an-email",
                  "mission": " hi ",
                  "tags": ["", "this-tag-is-way-too-long-exceeding-forty-characters"]
                }
                """;
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.path", is("/api/profiles")))
                .andExpect(jsonPath("$.errors").isNotEmpty());

        // >10 tags -> 400
        String tooManyTags = """
                {
                  "organizationName": "Valid Org",
                  "email": "valid@example.test",
                  "mission": "Valid mission statement",
                  "tags": ["t1","t2","t3","t4","t5","t6","t7","t8","t9","t10","t11"]
                }
                """;
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tooManyTags))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        long id = createSampleProfile();
        mockMvc.perform(put("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void putReplacesAllEditableFieldsWhilePreservingId() throws Exception {
        long id = createSampleProfile();

        String replaceBody = """
                {
                  "organizationName": "  River & Bay Collective  ",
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
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void patchSupportsEmptyNoOpTagsClearAndRejectsExplicitNull() throws Exception {
        long id = createSampleProfile();

        // Empty {} is a valid no-op -> 200
        mockMvc.perform(patch("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationName", is("River Cleanup Collective")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("environment")));

        // Explicit null for provided field -> 400
        mockMvc.perform(patch("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationName\":null,\"mission\":\"Updated riverside cleanup mission\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Explicit null for tags -> 400
        mockMvc.perform(patch("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tags\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Partial update + tags: [] clears tags -> 200
        mockMvc.perform(patch("/api/profiles/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mission\":\"Updated riverside cleanup mission\",\"tags\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) id)))
                .andExpect(jsonPath("$.organizationName", is("River Cleanup Collective")))
                .andExpect(jsonPath("$.mission", is("Updated riverside cleanup mission")))
                .andExpect(jsonPath("$.tags", hasSize(0)));

        // Missing ID -> 404
        mockMvc.perform(patch("/api/profiles/{id}", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mission\":\"Valid mission\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchRejectsEmailBelongingToAnotherProfile() throws Exception {
        long firstId = createSampleProfile();
        createProfile("Park Friends", "parks@example.test", "Park stewardship", "[\"parks\"]");

        mockMvc.perform(patch("/api/profiles/{id}", firstId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"PARKS@EXAMPLE.TEST\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    void searchByTagPaginatesAndValidatesParams() throws Exception {
        createSampleProfile();

        mockMvc.perform(get("/api/profiles/search").param("tag", "EnViRoNmEnT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].organizationName", is("River Cleanup Collective")))
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.totalPages", is(1)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(true)));

        // Empty search results -> totalPages=0, first=true, last=true
        mockMvc.perform(get("/api/profiles/search").param("tag", "nonexistent-tag"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements", is(0)))
                .andExpect(jsonPath("$.totalPages", is(0)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(true)));

        // Blank tag -> 400
        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Missing tag param -> 400
        mockMvc.perform(get("/api/profiles/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void invalidIdsPagingMalformedJsonAndMethodNotAllowedReturnExpectedErrors() throws Exception {
        // Invalid IDs -> 400
        mockMvc.perform(get("/api/profiles/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
        mockMvc.perform(get("/api/profiles/-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
        mockMvc.perform(get("/api/profiles/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Invalid paging -> 400
        mockMvc.perform(get("/api/profiles").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
        mockMvc.perform(get("/api/profiles").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
        mockMvc.perform(get("/api/profiles").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Malformed JSON -> 400
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // 405 Method Not Allowed preserved
        mockMvc.perform(delete("/api/profiles/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status", is(405)));
    }
}
