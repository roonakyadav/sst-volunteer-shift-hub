package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record VolunteerShiftReplaceRequest(
        @NotBlank @Size(min = 2, max = 100) String title,
        @NotBlank @Size(min = 5, max = 1000) String description,
        @NotNull @Size(max = 10) List<@NotBlank @Size(max = 40) String> tags,
        @NotNull @Positive Long ownerId) {
    public VolunteerShiftReplaceRequest {
        title = RequestText.trim(title);
        description = RequestText.trim(description);
        tags = RequestText.trimEach(tags);
    }
}
