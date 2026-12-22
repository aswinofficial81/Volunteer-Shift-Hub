package edu.sst.volunteershifthub.dto;

import java.util.List;

public class OrganizerProfileResponse {

    private Long id;
    private String organizationName;
    private String email;
    private String mission;
    private List<String> tags;

    public OrganizerProfileResponse() {
    }

    public OrganizerProfileResponse(Long id, String organizationName, String email, String mission, List<String> tags) {
        this.id = id;
        this.organizationName = organizationName;
        this.email = email;
        this.mission = mission;
        this.tags = tags;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getOrganizationName() {
        return organizationName;
    }

    public void setOrganizationName(String organizationName) {
        this.organizationName = organizationName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMission() {
        return mission;
    }

    public void setMission(String mission) {
        this.mission = mission;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }
}
