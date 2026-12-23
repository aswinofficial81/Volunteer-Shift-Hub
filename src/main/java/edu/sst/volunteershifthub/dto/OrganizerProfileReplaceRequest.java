package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public class OrganizerProfileReplaceRequest {

    @NotBlank
    private String organizationName;

    @NotBlank
    @Email
    @Size(max = 254)
    private String email;

    @NotBlank
    private String mission;

    @NotNull
    @Size(max = 10)
    private List<@NotBlank String> tags;

    public OrganizerProfileReplaceRequest() {
    }

    public OrganizerProfileReplaceRequest(String organizationName, String email, String mission, List<String> tags) {
        this.organizationName = organizationName;
        this.email = email;
        this.mission = mission;
        this.tags = tags;
    }

    @AssertTrue(message = "organizationName must be between 2 and 100 characters after trimming")
    public boolean isOrganizationNameLengthValid() {
        if (organizationName == null || organizationName.isBlank()) {
            return true;
        }
        int len = organizationName.trim().length();
        return len >= 2 && len <= 100;
    }

    @AssertTrue(message = "mission must be between 5 and 1000 characters after trimming")
    public boolean isMissionLengthValid() {
        if (mission == null || mission.isBlank()) {
            return true;
        }
        int len = mission.trim().length();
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
