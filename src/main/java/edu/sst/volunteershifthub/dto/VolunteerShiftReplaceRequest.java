package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public class VolunteerShiftReplaceRequest {

    @NotBlank
    private String title;

    @NotBlank
    private String description;

    @NotNull
    @Size(max = 10)
    private List<@NotBlank String> tags;

    @NotNull
    @Positive
    private Long ownerId;

    public VolunteerShiftReplaceRequest() {
    }

    public VolunteerShiftReplaceRequest(String title, String description, List<String> tags, Long ownerId) {
        this.title = title;
        this.description = description;
        this.tags = tags;
        this.ownerId = ownerId;
    }

    @AssertTrue(message = "title must be between 2 and 100 characters after trimming")
    public boolean isTitleLengthValid() {
        if (title == null || title.isBlank()) {
            return true;
        }
        int len = title.trim().length();
        return len >= 2 && len <= 100;
    }

    @AssertTrue(message = "description must be between 5 and 1000 characters after trimming")
    public boolean isDescriptionLengthValid() {
        if (description == null || description.isBlank()) {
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
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
}
