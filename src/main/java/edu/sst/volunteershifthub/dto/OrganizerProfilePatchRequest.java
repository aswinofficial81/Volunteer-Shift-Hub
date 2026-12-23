package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public class OrganizerProfilePatchRequest {

    private String organizationName;
    private boolean organizationNameSet;

    @Email
    @Size(max = 254)
    private String email;
    private boolean emailSet;

    private String mission;
    private boolean missionSet;

    @Size(max = 10)
    private List<@NotBlank String> tags;
    private boolean tagsSet;

    public OrganizerProfilePatchRequest() {
    }

    public OrganizerProfilePatchRequest(String organizationName, String email, String mission, List<String> tags) {
        if (organizationName != null) {
            setOrganizationName(organizationName);
        }
        if (email != null) {
            setEmail(email);
        }
        if (mission != null) {
            setMission(mission);
        }
        if (tags != null) {
            setTags(tags);
        }
    }

    @AssertTrue(message = "organizationName must be between 2 and 100 characters after trimming")
    public boolean isOrganizationNameLengthValid() {
        if (organizationName == null) {
            return true;
        }
        int len = organizationName.trim().length();
        return len >= 2 && len <= 100;
    }

    @AssertTrue(message = "mission must be between 5 and 1000 characters after trimming")
    public boolean isMissionLengthValid() {
        if (mission == null) {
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
        this.organizationNameSet = true;
    }

    public boolean isOrganizationNameSet() {
        return organizationNameSet;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
        this.emailSet = true;
    }

    public boolean isEmailSet() {
        return emailSet;
    }

    public String getMission() {
        return mission;
    }

    public void setMission(String mission) {
        this.mission = mission;
        this.missionSet = true;
    }

    public boolean isMissionSet() {
        return missionSet;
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
}
