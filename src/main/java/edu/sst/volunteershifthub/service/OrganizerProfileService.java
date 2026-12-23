package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfilePageResponse;
import edu.sst.volunteershifthub.dto.OrganizerProfilePatchRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileReplaceRequest;
import edu.sst.volunteershifthub.dto.OrganizerProfileResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.exception.DuplicateOrganizerProfileEmailException;
import edu.sst.volunteershifthub.exception.InvalidRequestException;
import edu.sst.volunteershifthub.exception.OrganizerProfileNotFoundException;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrganizerProfileService {

    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MIN_MISSION_LENGTH = 5;
    private static final int MAX_MISSION_LENGTH = 1000;
    private static final int MAX_TAGS_COUNT = 10;
    private static final int MIN_TAG_LENGTH = 1;
    private static final int MAX_TAG_LENGTH = 40;

    private final OrganizerProfileRepository organizerProfileRepository;

    public OrganizerProfileService(OrganizerProfileRepository organizerProfileRepository) {
        this.organizerProfileRepository = organizerProfileRepository;
    }

    public OrganizerProfileResponse create(OrganizerProfileCreateRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        String organizationName = validateAndTrimText(
                request.getOrganizationName(), "organizationName", MIN_NAME_LENGTH, MAX_NAME_LENGTH);
        String email = validateAndTrimEmail(request.getEmail());
        String mission = validateAndTrimText(
                request.getMission(), "mission", MIN_MISSION_LENGTH, MAX_MISSION_LENGTH);
        List<String> tags = validateAndTrimTags(request.getTags());

        if (organizerProfileRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new DuplicateOrganizerProfileEmailException(
                    "Organizer profile with email already exists: " + email);
        }

        OrganizerProfile profile = new OrganizerProfile();
        profile.setOrganizationName(organizationName);
        profile.setEmail(email);
        profile.setMission(mission);
        profile.setTags(tags);

        OrganizerProfile saved = saveProfile(profile, email);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OrganizerProfilePageResponse findAll(int page, int size) {
        Pageable pageable = createPageable(page, size);
        Page<OrganizerProfile> resultPage = organizerProfileRepository.findAll(pageable);
        return toPageResponse(resultPage);
    }

    @Transactional(readOnly = true)
    public OrganizerProfileResponse findById(Long id) {
        OrganizerProfile profile = getProfileOrThrow(id);
        return toResponse(profile);
    }

    public OrganizerProfileResponse replace(Long id, OrganizerProfileReplaceRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        OrganizerProfile profile = getProfileOrThrow(id);
        String organizationName = validateAndTrimText(
                request.getOrganizationName(), "organizationName", MIN_NAME_LENGTH, MAX_NAME_LENGTH);
        String email = validateAndTrimEmail(request.getEmail());
        String mission = validateAndTrimText(
                request.getMission(), "mission", MIN_MISSION_LENGTH, MAX_MISSION_LENGTH);
        List<String> tags = validateAndTrimTags(request.getTags());

        ensureEmailAvailableForId(email, id);

        profile.setOrganizationName(organizationName);
        profile.setEmail(email);
        profile.setMission(mission);
        profile.setTags(tags);

        OrganizerProfile saved = saveProfile(profile, email);
        return toResponse(saved);
    }

    public OrganizerProfileResponse patch(Long id, OrganizerProfilePatchRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        OrganizerProfile profile = getProfileOrThrow(id);

        if (request.isOrganizationNameSet()) {
            if (request.getOrganizationName() == null) {
                throw new InvalidRequestException("organizationName must not be null");
            }
            profile.setOrganizationName(validateAndTrimText(
                    request.getOrganizationName(), "organizationName", MIN_NAME_LENGTH, MAX_NAME_LENGTH));
        }

        if (request.isEmailSet()) {
            if (request.getEmail() == null) {
                throw new InvalidRequestException("email must not be null");
            }
            String email = validateAndTrimEmail(request.getEmail());
            ensureEmailAvailableForId(email, id);
            profile.setEmail(email);
        }

        if (request.isMissionSet()) {
            if (request.getMission() == null) {
                throw new InvalidRequestException("mission must not be null");
            }
            profile.setMission(validateAndTrimText(
                    request.getMission(), "mission", MIN_MISSION_LENGTH, MAX_MISSION_LENGTH));
        }

        if (request.isTagsSet()) {
            if (request.getTags() == null) {
                throw new InvalidRequestException("tags must not be null");
            }
            profile.setTags(validateAndTrimTags(request.getTags()));
        }

        OrganizerProfile saved = saveProfile(profile, profile.getEmail());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OrganizerProfilePageResponse searchByTag(String tag, int page, int size) {
        String trimmedTag = validateAndTrimText(tag, "tag", MIN_TAG_LENGTH, MAX_TAG_LENGTH);
        Pageable pageable = createPageable(page, size);
        Page<OrganizerProfile> resultPage = organizerProfileRepository.findDistinctByTag(trimmedTag, pageable);
        return toPageResponse(resultPage);
    }

    private OrganizerProfile getProfileOrThrow(Long id) {
        return organizerProfileRepository.findById(id)
                .orElseThrow(() -> new OrganizerProfileNotFoundException(id));
    }

    private void ensureEmailAvailableForId(String email, Long id) {
        organizerProfileRepository.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateOrganizerProfileEmailException(
                            "Organizer profile with email already exists: " + email);
                });
    }

    private OrganizerProfile saveProfile(OrganizerProfile profile, String email) {
        try {
            return organizerProfileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateOrganizerProfileEmailException(
                    "Organizer profile with email already exists: " + email, ex);
        }
    }

    private Pageable createPageable(int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > 100) {
            throw new InvalidRequestException("size must be between 1 and 100");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
    }

    private String validateAndTrimText(String value, String fieldName, int minLength, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(fieldName + " must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() < minLength || trimmed.length() > maxLength) {
            throw new InvalidRequestException(
                    fieldName + " must be between " + minLength + " and " + maxLength + " characters after trimming");
        }
        return trimmed;
    }

    private String validateAndTrimEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new InvalidRequestException("email must not be blank");
        }
        String trimmed = email.trim();
        if (trimmed.length() > MAX_EMAIL_LENGTH) {
            throw new InvalidRequestException("email must not exceed " + MAX_EMAIL_LENGTH + " characters");
        }
        return trimmed;
    }

    private List<String> validateAndTrimTags(List<String> tags) {
        if (tags == null) {
            throw new InvalidRequestException("tags must not be null");
        }
        if (tags.size() > MAX_TAGS_COUNT) {
            throw new InvalidRequestException("tags must contain at most " + MAX_TAGS_COUNT + " items");
        }
        List<String> trimmedTags = new ArrayList<>(tags.size());
        for (String tag : tags) {
            trimmedTags.add(validateAndTrimText(tag, "tag", MIN_TAG_LENGTH, MAX_TAG_LENGTH));
        }
        return trimmedTags;
    }

    private OrganizerProfilePageResponse toPageResponse(Page<OrganizerProfile> resultPage) {
        List<OrganizerProfileResponse> content = resultPage.getContent().stream()
                .map(this::toResponse)
                .toList();
        return new OrganizerProfilePageResponse(
                content,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.isFirst(),
                resultPage.isLast()
        );
    }

    private OrganizerProfileResponse toResponse(OrganizerProfile profile) {
        List<String> tags = profile.getTags() == null ? new ArrayList<>() : new ArrayList<>(profile.getTags());
        return new OrganizerProfileResponse(
                profile.getId(),
                profile.getOrganizationName(),
                profile.getEmail(),
                profile.getMission(),
                tags
        );
    }
}
