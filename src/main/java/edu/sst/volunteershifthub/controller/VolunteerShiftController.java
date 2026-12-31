package edu.sst.volunteershifthub.controller;

import edu.sst.volunteershifthub.dto.*;
import edu.sst.volunteershifthub.service.VolunteerShiftService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/listings")
public class VolunteerShiftController {
    private final VolunteerShiftService service;

    public VolunteerShiftController(VolunteerShiftService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VolunteerShiftResponse create(@Valid @RequestBody VolunteerShiftCreateRequest request) {
        return service.create(request);
    }

    @GetMapping
    public VolunteerShiftPageResponse findAll(@Valid @ModelAttribute Paging paging) {
        return service.findAll(paging.getPage(), paging.getSize());
    }

    @GetMapping("/{id}")
    public VolunteerShiftResponse findById(@PathVariable @Positive Long id) { return service.findById(id); }

    @PutMapping("/{id}")
    public VolunteerShiftResponse replace(@PathVariable @Positive Long id, @Valid @RequestBody VolunteerShiftReplaceRequest request) {
        return service.replace(id, request);
    }

    @PatchMapping("/{id}")
    public VolunteerShiftResponse patch(@PathVariable @Positive Long id, @Valid @RequestBody VolunteerShiftPatchRequest request) {
        return service.patch(id, request);
    }

    @GetMapping("/search")
    public VolunteerShiftPageResponse searchByTag(@RequestParam @NotBlank String tag, @Valid @ModelAttribute Paging paging) {
        return service.searchByTag(tag, paging.getPage(), paging.getSize());
    }

    @GetMapping("/by-owner/{ownerId}")
    public VolunteerShiftPageResponse findByOwnerId(@PathVariable @Positive Long ownerId, @Valid @ModelAttribute Paging paging) {
        return service.findByOwnerId(ownerId, paging.getPage(), paging.getSize());
    }
}
