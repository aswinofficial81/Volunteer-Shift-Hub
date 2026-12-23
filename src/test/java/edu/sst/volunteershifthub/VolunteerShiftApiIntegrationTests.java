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
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:shift_api_test;DB_CLOSE_DELAY=-1")
class VolunteerShiftApiIntegrationTests {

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

    private long createProfile(String name, String email) throws Exception {
        String body = """
                {
                  "organizationName": "%s",
                  "email": "%s",
                  "mission": "Organizes riverside cleanups",
                  "tags": ["environment"]
                }
                """.formatted(name, email);
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    private long createShift(String title, String description, String tagsJson, long ownerId) throws Exception {
        String body = """
                {
                  "title": "%s",
                  "description": "%s",
                  "tags": %s,
                  "ownerId": %d
                }
                """.formatted(title, description, tagsJson, ownerId);
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    private long createSampleShift(long ownerId) throws Exception {
        return createShift(
                "Riverside sorting shift",
                "Saturday 09:00 at the east entrance",
                "[\"cleanup\"]",
                ownerId
        );
    }

    @Test
    void createGetListPaginatedAndMissingOwnerOrRecord404() throws Exception {
        // Empty collection pagination
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalPages", is(0)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(true)));

        long ownerId = createProfile("River Cleanup Collective", "river-team@example.test");
        long shiftId1 = createSampleShift(ownerId);
        createShift("Canal bank cleanup", "Sunday 10:00 at canal bridge", "[\"cleanup\"]", ownerId);

        // Unknown owner -> 404 ErrorResponse
        String unknownOwnerBody = """
                {
                  "title": "Orphan shift",
                  "description": "Should fail with 404",
                  "tags": ["cleanup"],
                  "ownerId": 999999
                }
                """;
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownOwnerBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.path", is("/api/listings")));

        // Paginated GET /api/listings?page=0&size=1
        mockMvc.perform(get("/api/listings").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id", is((int) shiftId1)))
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(false)));

        // Out-of-range page
        mockMvc.perform(get("/api/listings").param("page", "4").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.totalPages", is(2)));

        // Get by ID -> 200
        mockMvc.perform(get("/api/listings/{id}", shiftId1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Riverside sorting shift")));

        // Get missing ID -> 404
        mockMvc.perform(get("/api/listings/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void createAndPutValidationFailuresReturn400() throws Exception {
        String invalidBody = """
                {
                  "title": "x",
                  "description": "no",
                  "tags": [""],
                  "ownerId": 0
                }
                """;
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.errors").isNotEmpty());

        long ownerId = createProfile("River Cleanup Collective", "river-team@example.test");
        long shiftId = createSampleShift(ownerId);

        mockMvc.perform(put("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void putReplacesFullStateAndOwnerWhilePreservingId() throws Exception {
        long owner1 = createProfile("River Cleanup Collective", "river-team@example.test");
        long owner2 = createProfile("Park Friends", "parks@example.test");
        long shiftId = createSampleShift(owner1);

        String replaceBody = """
                {
                  "title": "  East bank deep clean  ",
                  "description": "Sunday 10:00 at the south gate",
                  "tags": ["restoration", "outdoors"],
                  "ownerId": %d
                }
                """.formatted(owner2);

        mockMvc.perform(put("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) shiftId)))
                .andExpect(jsonPath("$.title", is("East bank deep clean")))
                .andExpect(jsonPath("$.description", is("Sunday 10:00 at the south gate")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("restoration", "outdoors")))
                .andExpect(jsonPath("$.ownerId", is((int) owner2)));

        // Missing shift -> 404
        mockMvc.perform(put("/api/listings/{id}", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchSupportsNoOpTagsClearAndRejectsExplicitNull() throws Exception {
        long ownerId = createProfile("River Cleanup Collective", "river-team@example.test");
        long shiftId = createSampleShift(ownerId);

        // Empty {} no-op -> 200
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Riverside sorting shift")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("cleanup")));

        // Explicit null -> 400
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":null,\"description\":\"Saturday 10:30 at north entrance\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Explicit null tags -> 400
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tags\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));

        // Partial update + tags: [] clears tags -> 200
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Saturday 10:30 at the north entrance\",\"tags\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) shiftId)))
                .andExpect(jsonPath("$.title", is("Riverside sorting shift")))
                .andExpect(jsonPath("$.description", is("Saturday 10:30 at the north entrance")))
                .andExpect(jsonPath("$.tags", hasSize(0)))
                .andExpect(jsonPath("$.ownerId", is((int) ownerId)));

        // Unknown ownerId on PATCH -> 404
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\":999999}"))
                .andExpect(status().isNotFound());

        // Missing shift ID -> 404
        mockMvc.perform(patch("/api/listings/{id}", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Valid title\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchByTagAndByOwnerPaginateAndValidate() throws Exception {
        long owner1 = createProfile("River Cleanup Collective", "river-team@example.test");
        long owner2 = createProfile("Park Friends", "parks@example.test");
        createSampleShift(owner1);

        // Mixed-case tag search -> paginated 200
        mockMvc.perform(get("/api/listings/search").param("tag", "ClEaNuP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title", is("Riverside sorting shift")))
                .andExpect(jsonPath("$.totalElements", is(1)))
                .andExpect(jsonPath("$.totalPages", is(1)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(true)));

        // Empty search results -> totalPages=0, first=true, last=true
        mockMvc.perform(get("/api/listings/search").param("tag", "missing-tag"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements", is(0)))
                .andExpect(jsonPath("$.totalPages", is(0)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(true)));

        // By owner1 -> 1 shift
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", owner1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].ownerId", is((int) owner1)))
                .andExpect(jsonPath("$.totalElements", is(1)));

        // By owner2 -> empty page
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", owner2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalPages", is(0)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(true)));

        // Unknown owner -> 404
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));

        // Invalid ownerId / paging / tag -> 400
        mockMvc.perform(get("/api/listings/by-owner/0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/listings/search").param("tag", " "))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/listings").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/listings").param("size", "101"))
                .andExpect(status().isBadRequest());

        // 405 Method Not Allowed preserved
        mockMvc.perform(delete("/api/listings/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status", is(405)));
    }
}
