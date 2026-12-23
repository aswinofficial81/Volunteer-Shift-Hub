package edu.sst.volunteershifthub.controller;

import edu.sst.volunteershifthub.dto.VolunteerShiftCreateRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftPageResponse;
import edu.sst.volunteershifthub.dto.VolunteerShiftPatchRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftReplaceRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftResponse;
import edu.sst.volunteershifthub.service.VolunteerShiftService;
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
 * REST controller for managing volunteer shift listings.
 */
@RestController
@RequestMapping("/api/listings")
@Validated
public class VolunteerShiftController {

    private final VolunteerShiftService volunteerShiftService;

    public VolunteerShiftController(VolunteerShiftService volunteerShiftService) {
        this.volunteerShiftService = volunteerShiftService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VolunteerShiftResponse create(@Valid @RequestBody VolunteerShiftCreateRequest request) {
        return volunteerShiftService.create(request);
    }

    @GetMapping
    public VolunteerShiftPageResponse findAll(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return volunteerShiftService.findAll(page, size);
    }

    @GetMapping("/{id}")
    public VolunteerShiftResponse findById(@PathVariable @Positive Long id) {
        return volunteerShiftService.findById(id);
    }

    @PutMapping("/{id}")
    public VolunteerShiftResponse replace(
            @PathVariable @Positive Long id,
            @Valid @RequestBody VolunteerShiftReplaceRequest request) {
        return volunteerShiftService.replace(id, request);
    }

    @PatchMapping("/{id}")
    public VolunteerShiftResponse patch(
            @PathVariable @Positive Long id,
            @Valid @RequestBody VolunteerShiftPatchRequest request) {
        return volunteerShiftService.patch(id, request);
    }

    @GetMapping("/search")
    public VolunteerShiftPageResponse searchByTag(
            @RequestParam @NotBlank @Size(min = 1, max = 40) String tag,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return volunteerShiftService.searchByTag(tag, page, size);
    }

    @GetMapping("/by-owner/{ownerId}")
    public VolunteerShiftPageResponse findByOwnerId(
            @PathVariable @Positive Long ownerId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        return volunteerShiftService.findByOwnerId(ownerId, page, size);
    }
}
