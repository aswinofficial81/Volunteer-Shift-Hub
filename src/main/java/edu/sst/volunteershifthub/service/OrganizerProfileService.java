package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileReplaceRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class OrganizerProfileService {

    private final OrganizerProfileRepository organizerProfileRepository;

    public OrganizerProfileService(OrganizerProfileRepository organizerProfileRepository) {
        this.organizerProfileRepository = organizerProfileRepository;
    }

    public OrganizerProfileResponse create(OrganizerProfileCreateRequest request) {
        String trimmedEmail = request.getEmail().trim();
        if (organizerProfileRepository.findByEmailIgnoreCase(trimmedEmail).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Organizer profile with email already exists: " + trimmedEmail);
        }

        OrganizerProfile profile = new OrganizerProfile();
        profile.setOrganizationName(request.getOrganizationName());
        profile.setEmail(trimmedEmail);
        profile.setMission(request.getMission());
        profile.setTags(copyTags(request.getTags()));

        OrganizerProfile saved = organizerProfileRepository.save(profile);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<OrganizerProfileResponse> findAll() {
        return organizerProfileRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizerProfileResponse findById(Long id) {
        OrganizerProfile profile = getProfileOrThrow(id);
        return toResponse(profile);
    }

    public OrganizerProfileResponse replace(Long id, OrganizerProfileReplaceRequest request) {
        OrganizerProfile profile = getProfileOrThrow(id);
        String trimmedEmail = request.getEmail().trim();
        ensureEmailAvailableForId(trimmedEmail, id);

        profile.setOrganizationName(request.getOrganizationName());
        profile.setEmail(trimmedEmail);
        profile.setMission(request.getMission());
        profile.setTags(copyTags(request.getTags()));

        OrganizerProfile saved = organizerProfileRepository.save(profile);
        return toResponse(saved);
    }

    public OrganizerProfileResponse patch(Long id, OrganizerProfilePatchRequest request) {
        OrganizerProfile profile = getProfileOrThrow(id);

        if (request.getOrganizationName() != null) {
            if (request.getOrganizationName().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "organizationName must not be blank");
            }
            profile.setOrganizationName(request.getOrganizationName());
        }

        if (request.getEmail() != null) {
            if (request.getEmail().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "email must not be blank");
            }
            String trimmedEmail = request.getEmail().trim();
            ensureEmailAvailableForId(trimmedEmail, id);
            profile.setEmail(trimmedEmail);
        }

        if (request.getMission() != null) {
            if (request.getMission().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "mission must not be blank");
            }
            profile.setMission(request.getMission());
        }

        if (request.getTags() != null) {
            validateTags(request.getTags());
            profile.setTags(copyTags(request.getTags()));
        }

        OrganizerProfile saved = organizerProfileRepository.save(profile);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<OrganizerProfileResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            return List.of();
        }
        return organizerProfileRepository.findDistinctByTag(tag.trim()).stream()
                .map(this::toResponse)
                .toList();
    }

    private OrganizerProfile getProfileOrThrow(Long id) {
        return organizerProfileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Organizer profile not found: " + id));
    }

    private void ensureEmailAvailableForId(String email, Long id) {
        organizerProfileRepository.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT, "Organizer profile with email already exists: " + email);
                });
    }

    private void validateTags(List<String> tags) {
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tags must not contain blank values");
            }
        }
    }

    private List<String> copyTags(List<String> tags) {
        return tags == null ? new ArrayList<>() : new ArrayList<>(tags);
    }

    private OrganizerProfileResponse toResponse(OrganizerProfile profile) {
        return new OrganizerProfileResponse(
                profile.getId(),
                profile.getOrganizationName(),
                profile.getEmail(),
                profile.getMission(),
                copyTags(profile.getTags())
        );
    }
}
