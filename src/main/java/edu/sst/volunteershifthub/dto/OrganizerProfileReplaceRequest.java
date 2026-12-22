package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public class OrganizerProfileReplaceRequest {

    @NotBlank
    private String organizationName;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String mission;

    @NotNull
    private List<@NotBlank String> tags;

    public OrganizerProfileReplaceRequest() {
    }

    public OrganizerProfileReplaceRequest(String organizationName, String email, String mission, List<String> tags) {
        this.organizationName = organizationName;
        this.email = email;
        this.mission = mission;
        this.tags = tags;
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
