package edu.sst.volunteershifthub.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.*;
import java.util.List;

public class VolunteerShiftPatchRequest {
    @Size(min = 2, max = 100)
    private String title;

    @Size(min = 5, max = 1000)
    private String description;

    @Size(max = 10)
    private List<@NotBlank @Size(max = 40) String> tags;

    @Positive
    private Long ownerId;

    public String title() { return title; }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setTitle(String title) {
        this.title = RequestText.trim(title);
    }

    public String description() { return description; }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setDescription(String description) {
        this.description = RequestText.trim(description);
    }

    public List<String> tags() { return tags; }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setTags(List<String> tags) {
        this.tags = RequestText.trimEach(tags);
    }

    public Long ownerId() { return ownerId; }

    @JsonSetter(nulls = Nulls.FAIL)
    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
}
