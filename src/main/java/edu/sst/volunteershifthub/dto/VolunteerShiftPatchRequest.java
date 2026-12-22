package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class VolunteerShiftPatchRequest {

    private String title;

    private String description;

    private List<@NotBlank String> tags;

    private Long ownerId;

    public VolunteerShiftPatchRequest() {
    }

    public VolunteerShiftPatchRequest(String title, String description, List<String> tags, Long ownerId) {
        this.title = title;
        this.description = description;
        this.tags = tags;
        this.ownerId = ownerId;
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
