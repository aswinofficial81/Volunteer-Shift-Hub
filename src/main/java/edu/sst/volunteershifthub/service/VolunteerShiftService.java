package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.VolunteerShiftCreateRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftPageResponse;
import edu.sst.volunteershifthub.dto.VolunteerShiftPatchRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftReplaceRequest;
import edu.sst.volunteershifthub.dto.VolunteerShiftResponse;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.exception.InvalidRequestException;
import edu.sst.volunteershifthub.exception.OrganizerProfileNotFoundException;
import edu.sst.volunteershifthub.exception.VolunteerShiftNotFoundException;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class VolunteerShiftService {

    private static final int MIN_TITLE_LENGTH = 2;
    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MIN_DESCRIPTION_LENGTH = 5;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_TAGS_COUNT = 10;
    private static final int MIN_TAG_LENGTH = 1;
    private static final int MAX_TAG_LENGTH = 40;

    private final VolunteerShiftRepository volunteerShiftRepository;
    private final OrganizerProfileRepository organizerProfileRepository;

    public VolunteerShiftService(
            VolunteerShiftRepository volunteerShiftRepository,
            OrganizerProfileRepository organizerProfileRepository) {
        this.volunteerShiftRepository = volunteerShiftRepository;
        this.organizerProfileRepository = organizerProfileRepository;
    }

    public VolunteerShiftResponse create(VolunteerShiftCreateRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        String title = validateAndTrimText(request.getTitle(), "title", MIN_TITLE_LENGTH, MAX_TITLE_LENGTH);
        String description = validateAndTrimText(
                request.getDescription(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH);
        List<String> tags = validateAndTrimTags(request.getTags());
        OrganizerProfile owner = getOwnerOrThrow(validateOwnerId(request.getOwnerId()));

        VolunteerShift shift = new VolunteerShift();
        shift.setTitle(title);
        shift.setDescription(description);
        shift.setTags(tags);
        shift.setOwner(owner);

        VolunteerShift saved = volunteerShiftRepository.save(shift);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public VolunteerShiftPageResponse findAll(int page, int size) {
        Pageable pageable = createPageable(page, size);
        Page<VolunteerShift> resultPage = volunteerShiftRepository.findAll(pageable);
        return toPageResponse(resultPage);
    }

    @Transactional(readOnly = true)
    public VolunteerShiftResponse findById(Long id) {
        VolunteerShift shift = getShiftOrThrow(id);
        return toResponse(shift);
    }

    public VolunteerShiftResponse replace(Long id, VolunteerShiftReplaceRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        VolunteerShift shift = getShiftOrThrow(id);
        String title = validateAndTrimText(request.getTitle(), "title", MIN_TITLE_LENGTH, MAX_TITLE_LENGTH);
        String description = validateAndTrimText(
                request.getDescription(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH);
        List<String> tags = validateAndTrimTags(request.getTags());
        OrganizerProfile owner = getOwnerOrThrow(validateOwnerId(request.getOwnerId()));

        shift.setTitle(title);
        shift.setDescription(description);
        shift.setTags(tags);
        shift.setOwner(owner);

        VolunteerShift saved = volunteerShiftRepository.save(shift);
        return toResponse(saved);
    }

    public VolunteerShiftResponse patch(Long id, VolunteerShiftPatchRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        VolunteerShift shift = getShiftOrThrow(id);

        if (request.isTitleSet()) {
            if (request.getTitle() == null) {
                throw new InvalidRequestException("title must not be null");
            }
            shift.setTitle(validateAndTrimText(request.getTitle(), "title", MIN_TITLE_LENGTH, MAX_TITLE_LENGTH));
        }

        if (request.isDescriptionSet()) {
            if (request.getDescription() == null) {
                throw new InvalidRequestException("description must not be null");
            }
            shift.setDescription(validateAndTrimText(
                    request.getDescription(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH));
        }

        if (request.isOwnerIdSet()) {
            if (request.getOwnerId() == null) {
                throw new InvalidRequestException("ownerId must not be null");
            }
            OrganizerProfile owner = getOwnerOrThrow(validateOwnerId(request.getOwnerId()));
            shift.setOwner(owner);
        }

        if (request.isTagsSet()) {
            if (request.getTags() == null) {
                throw new InvalidRequestException("tags must not be null");
            }
            shift.setTags(validateAndTrimTags(request.getTags()));
        }

        VolunteerShift saved = volunteerShiftRepository.save(shift);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public VolunteerShiftPageResponse searchByTag(String tag, int page, int size) {
        String trimmedTag = validateAndTrimText(tag, "tag", MIN_TAG_LENGTH, MAX_TAG_LENGTH);
        Pageable pageable = createPageable(page, size);
        Page<VolunteerShift> resultPage = volunteerShiftRepository.findDistinctByTag(trimmedTag, pageable);
        return toPageResponse(resultPage);
    }

    @Transactional(readOnly = true)
    public VolunteerShiftPageResponse findByOwnerId(Long ownerId, int page, int size) {
        Long validOwnerId = validateOwnerId(ownerId);
        if (!organizerProfileRepository.existsById(validOwnerId)) {
            throw new OrganizerProfileNotFoundException(validOwnerId);
        }
        Pageable pageable = createPageable(page, size);
        Page<VolunteerShift> resultPage = volunteerShiftRepository.findByOwner_Id(validOwnerId, pageable);
        return toPageResponse(resultPage);
    }

    private VolunteerShift getShiftOrThrow(Long id) {
        return volunteerShiftRepository.findById(id)
                .orElseThrow(() -> new VolunteerShiftNotFoundException(id));
    }

    private OrganizerProfile getOwnerOrThrow(Long ownerId) {
        return organizerProfileRepository.findById(ownerId)
                .orElseThrow(() -> new OrganizerProfileNotFoundException(ownerId));
    }

    private Long validateOwnerId(Long ownerId) {
        if (ownerId == null || ownerId <= 0) {
            throw new InvalidRequestException("ownerId must be a positive number");
        }
        return ownerId;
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

    private VolunteerShiftPageResponse toPageResponse(Page<VolunteerShift> resultPage) {
        List<VolunteerShiftResponse> content = resultPage.getContent().stream()
                .map(this::toResponse)
                .toList();
        return new VolunteerShiftPageResponse(
                content,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.isFirst(),
                resultPage.isLast()
        );
    }

    private VolunteerShiftResponse toResponse(VolunteerShift shift) {
        List<String> tags = shift.getTags() == null ? new ArrayList<>() : new ArrayList<>(shift.getTags());
        return new VolunteerShiftResponse(
                shift.getId(),
                shift.getTitle(),
                shift.getDescription(),
                tags,
                shift.getOwner().getId()
        );
    }
}
