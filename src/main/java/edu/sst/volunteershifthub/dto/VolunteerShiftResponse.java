package edu.sst.volunteershifthub.dto;

import java.util.List;

public class VolunteerShiftResponse {

    private Long id;
    private String title;
    private String description;
    private List<String> tags;
    private Long ownerId;

    public VolunteerShiftResponse() {
    }

    public VolunteerShiftResponse(Long id, String title, String description, List<String> tags, Long ownerId) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.tags = tags;
        this.ownerId = ownerId;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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
