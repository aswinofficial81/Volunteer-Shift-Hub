package edu.sst.volunteershifthub.controller;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePageResponse;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileReplaceRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for managing organizer profiles.
 */
@RestController
@RequestMapping("/api/profiles")
@Validated
public class OrganizerProfileController {

    private final OrganizerProfileService organizerProfileService;

    public OrganizerProfileController(OrganizerProfileService organizerProfileService) {
        this.organizerProfileService = organizerProfileService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizerProfileResponse create(@Valid @RequestBody OrganizerProfileCreateRequest request) {
        return organizerProfileService.create(request);
    }

    @GetMapping
    public OrganizerProfilePageResponse findAll(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return organizerProfileService.findAll(page, size);
    }

    @GetMapping("/{id}")
    public OrganizerProfileResponse findById(@PathVariable @Positive Long id) {
        return organizerProfileService.findById(id);
    }

    @PutMapping("/{id}")
    public OrganizerProfileResponse replace(
            @PathVariable @Positive Long id,
            @Valid @RequestBody OrganizerProfileReplaceRequest request) {
        return organizerProfileService.replace(id, request);
    }

    @PatchMapping("/{id}")
    public OrganizerProfileResponse patch(
            @PathVariable @Positive Long id,
            @Valid @RequestBody OrganizerProfilePatchRequest request) {
        return organizerProfileService.patch(id, request);
    }

    @GetMapping("/search")
    public OrganizerProfilePageResponse searchByTag(
            @RequestParam @NotBlank @Size(min = 1, max = 40) String tag,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return organizerProfileService.searchByTag(tag, page, size);
    }
}
