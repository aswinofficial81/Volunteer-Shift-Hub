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

    private long createSampleShift(long ownerId) throws Exception {
        String body = """
                {
                  "title": "Riverside sorting shift",
                  "description": "Saturday 09:00 at the east entrance",
                  "tags": ["cleanup"],
                  "ownerId": %d
                }
                """.formatted(ownerId);
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.title", is("Riverside sorting shift")))
                .andExpect(jsonPath("$.description", is("Saturday 09:00 at the east entrance")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("cleanup")))
                .andExpect(jsonPath("$.ownerId", is((int) ownerId)))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    @Test
    void createGetListAndMissingOwnerOrRecord404() throws Exception {
        long ownerId = createProfile("River Cleanup Collective", "river-team@example.test");
        long shiftId = createSampleShift(ownerId);

        // Unknown owner -> 404
        String unknownOwnerBody = """
                {
                  "title": "Orphan shift",
                  "description": "Should fail",
                  "tags": ["cleanup"],
                  "ownerId": 999999
                }
                """;
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownOwnerBody))
                .andExpect(status().isNotFound());

        // Get all -> 200
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) shiftId)));

        // Get by ID -> 200
        mockMvc.perform(get("/api/listings/{id}", shiftId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Riverside sorting shift")));

        // Get missing ID -> 404
        mockMvc.perform(get("/api/listings/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void createValidationFailuresReturn400() throws Exception {
        String invalidBody = """
                {
                  "title": "",
                  "description": " ",
                  "tags": [""],
                  "ownerId": null
                }
                """;
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void putReplacesFullStateAndOwnerWhilePreservingId() throws Exception {
        long owner1 = createProfile("River Cleanup Collective", "river-team@example.test");
        long owner2 = createProfile("Park Friends", "parks@example.test");
        long shiftId = createSampleShift(owner1);

        String replaceBody = """
                {
                  "title": "East bank deep clean",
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
    void patchUpdatesOnlyNonNullFieldsAndPreservesNullOrOmittedFieldsAndId() throws Exception {
        long ownerId = createProfile("River Cleanup Collective", "river-team@example.test");
        long shiftId = createSampleShift(ownerId);

        String patchBody = """
                {
                  "title": null,
                  "description": "Saturday 10:30 at the north entrance"
                }
                """;
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) shiftId)))
                .andExpect(jsonPath("$.title", is("Riverside sorting shift")))
                .andExpect(jsonPath("$.description", is("Saturday 10:30 at the north entrance")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("cleanup")))
                .andExpect(jsonPath("$.ownerId", is((int) ownerId)));

        // Blank non-null field -> 400
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // Unknown ownerId on PATCH -> 404
        mockMvc.perform(patch("/api/listings/{id}", shiftId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\":999999}"))
                .andExpect(status().isNotFound());

        // Missing shift ID -> 404
        mockMvc.perform(patch("/api/listings/{id}", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Valid\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchByTagAndByOwnerWorkAsExpected() throws Exception {
        long owner1 = createProfile("River Cleanup Collective", "river-team@example.test");
        long owner2 = createProfile("Park Friends", "parks@example.test");
        createSampleShift(owner1);

        // Mixed-case tag search -> 200
        mockMvc.perform(get("/api/listings/search").param("tag", "ClEaNuP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Riverside sorting shift")));

        // Empty search results -> []
        mockMvc.perform(get("/api/listings/search").param("tag", "missing-tag"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // By owner1 -> 1 shift
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", owner1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ownerId", is((int) owner1)));

        // By owner2 -> []
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", owner2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Unknown owner -> 404
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", 999999L))
                .andExpect(status().isNotFound());
    }
}
