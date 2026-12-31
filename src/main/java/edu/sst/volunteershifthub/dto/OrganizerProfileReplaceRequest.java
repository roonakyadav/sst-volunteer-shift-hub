package edu.sst.volunteershifthub.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record OrganizerProfileReplaceRequest(
        @NotBlank @Size(min = 2, max = 100) String organizationName,
        @NotBlank @Email(regexp = RequestText.EMAIL_FORMAT) @Size(min = 1, max = 254) String email,
        @NotBlank @Size(min = 5, max = 1000) String mission,
        @NotNull @Size(max = 10) List<@NotBlank @Size(max = 40) String> causes) {
    public OrganizerProfileReplaceRequest {
        organizationName = RequestText.trim(organizationName);
        email = RequestText.trim(email);
        mission = RequestText.trim(mission);
        causes = RequestText.trimEach(causes);
    }
}
