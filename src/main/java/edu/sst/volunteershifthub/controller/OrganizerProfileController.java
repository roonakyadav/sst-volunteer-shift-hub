package edu.sst.volunteershifthub.controller;

import edu.sst.volunteershifthub.dto.*;
import edu.sst.volunteershifthub.service.OrganizerProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profiles")
public class OrganizerProfileController {
    private final OrganizerProfileService service;

    public OrganizerProfileController(OrganizerProfileService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizerProfileResponse create(@Valid @RequestBody OrganizerProfileCreateRequest request) {
        return service.create(request);
    }

    @GetMapping
    public OrganizerProfilePageResponse findAll(@Valid @ModelAttribute Paging paging) {
        return service.findAll(paging.getPage(), paging.getSize());
    }

    @GetMapping("/{id}")
    public OrganizerProfileResponse findById(@PathVariable @Positive Long id) { return service.findById(id); }

    @PutMapping("/{id}")
    public OrganizerProfileResponse replace(@PathVariable @Positive Long id, @Valid @RequestBody OrganizerProfileReplaceRequest request) {
        return service.replace(id, request);
    }

    @PatchMapping("/{id}")
    public OrganizerProfileResponse patch(@PathVariable @Positive Long id, @Valid @RequestBody OrganizerProfilePatchRequest request) {
        return service.patch(id, request);
    }

    @GetMapping("/search")
    public OrganizerProfilePageResponse searchByTag(@RequestParam @NotBlank String tag, @Valid @ModelAttribute Paging paging) {
        return service.searchByTag(tag, paging.getPage(), paging.getSize());
    }
}
