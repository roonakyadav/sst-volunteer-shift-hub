package edu.sst.volunteershifthub.dto;

import java.util.List;
import org.springframework.data.domain.Page;

public record OrganizerProfilePageResponse(
        List<OrganizerProfileResponse> content, int page, int size, long totalElements,
        int totalPages, boolean first, boolean last) {
    public static OrganizerProfilePageResponse from(Page<OrganizerProfileResponse> page) {
        return new OrganizerProfilePageResponse(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.getTotalElements() == 0 || page.isFirst(),
                (long) page.getNumber() + 1 >= page.getTotalPages());
    }
}
