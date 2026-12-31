package edu.sst.volunteershifthub.dto;

import java.util.List;
import org.springframework.data.domain.Page;

public record VolunteerShiftPageResponse(
        List<VolunteerShiftResponse> content, int page, int size, long totalElements,
        int totalPages, boolean first, boolean last) {
    public static VolunteerShiftPageResponse from(Page<VolunteerShiftResponse> page) {
        return new VolunteerShiftPageResponse(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.getTotalElements() == 0 || page.isFirst(),
                (long) page.getNumber() + 1 >= page.getTotalPages());
    }
}
