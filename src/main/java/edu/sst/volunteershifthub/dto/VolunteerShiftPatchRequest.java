package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public class VolunteerShiftPatchRequest {

    private String title;
    private boolean titleSet;

    private String description;
    private boolean descriptionSet;

    @Size(max = 10)
    private List<@NotBlank String> tags;
    private boolean tagsSet;

    @Positive
    private Long ownerId;
    private boolean ownerIdSet;

    public VolunteerShiftPatchRequest() {
    }

    public VolunteerShiftPatchRequest(String title, String description, List<String> tags, Long ownerId) {
        if (title != null) {
            setTitle(title);
        }
        if (description != null) {
            setDescription(description);
        }
        if (tags != null) {
            setTags(tags);
        }
        if (ownerId != null) {
            setOwnerId(ownerId);
        }
    }

    @AssertTrue(message = "title must be between 2 and 100 characters after trimming")
    public boolean isTitleLengthValid() {
        if (title == null) {
            return true;
        }
        int len = title.trim().length();
        return len >= 2 && len <= 100;
    }

    @AssertTrue(message = "description must be between 5 and 1000 characters after trimming")
    public boolean isDescriptionLengthValid() {
        if (description == null) {
            return true;
        }
        int len = description.trim().length();
        return len >= 5 && len <= 1000;
    }

    @AssertTrue(message = "each tag must be between 1 and 40 characters after trimming")
    public boolean isTagsLengthValid() {
        if (tags == null) {
            return true;
        }
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                continue;
            }
            int len = tag.trim().length();
            if (len < 1 || len > 40) {
                return false;
            }
        }
        return true;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
        this.titleSet = true;
    }

    public boolean isTitleSet() {
        return titleSet;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
        this.descriptionSet = true;
    }

    public boolean isDescriptionSet() {
        return descriptionSet;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
        this.tagsSet = true;
    }

    public boolean isTagsSet() {
        return tagsSet;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
        this.ownerIdSet = true;
    }

    public boolean isOwnerIdSet() {
        return ownerIdSet;
    }
}
