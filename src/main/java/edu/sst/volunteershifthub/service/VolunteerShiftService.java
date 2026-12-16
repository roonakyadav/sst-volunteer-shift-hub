package edu.sst.volunteershifthub.service;


import edu.sst.volunteershifthub.dto.*;
import edu.sst.volunteershifthub.entity.*;
import edu.sst.volunteershifthub.repository.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class VolunteerShiftService {
    private final VolunteerShiftRepository repository;
    private final OrganizerProfileRepository profiles;

    public VolunteerShiftService(VolunteerShiftRepository repository, OrganizerProfileRepository profiles) {
        this.repository = repository;
        this.profiles = profiles;
    }

    @Transactional
    public VolunteerShiftResponse create(VolunteerShiftCreateRequest request) {
        VolunteerShift shift = new VolunteerShift();
        apply(shift, request.title(), request.description(), request.tags(), request.ownerId());
        return response(repository.save(shift));
    }

    public List<VolunteerShiftResponse> findAll() {
        return repository.findAll().stream().map(this::response).toList();
    }

    public VolunteerShiftResponse findById(Long id) { return response(require(id)); }

    @Transactional
    public VolunteerShiftResponse replace(Long id, VolunteerShiftReplaceRequest request) {
        VolunteerShift shift = require(id);
        apply(shift, request.title(), request.description(), request.tags(), request.ownerId());
        return response(repository.save(shift));
    }

    @Transactional
    public VolunteerShiftResponse patch(Long id, VolunteerShiftPatchRequest request) {
        VolunteerShift shift = require(id);
        apply(shift,
                request.title() == null ? shift.getTitle() : request.title(),
                request.description() == null ? shift.getDescription() : request.description(),
                request.tags() == null ? Set.copyOf(shift.getTags()) : request.tags(),
                request.ownerId() == null ? shift.getOwner().getId() : request.ownerId());
        return response(repository.save(shift));
    }

    public List<VolunteerShiftResponse> searchByTag(String tag) {
        return repository.findDistinctByTag(InputChecks.text(tag, "tag", 100)).stream().map(this::response).toList();
    }

    public List<VolunteerShiftResponse> findByOwnerId(Long ownerId) {
        owner(ownerId);
        return repository.findByOwner_Id(ownerId).stream().map(this::response).toList();
    }

    private VolunteerShift require(Long id) {
        return repository.findById(InputChecks.id(id)).orElseThrow(() -> InputChecks.missing("Listing"));
    }

    private OrganizerProfile owner(Long id) {
        return profiles.findById(InputChecks.id(id)).orElseThrow(() -> InputChecks.missing("Owner"));
    }

    private void apply(VolunteerShift shift, String title, String description, Set<String> tags, Long ownerId) {
        String cleanTitle = InputChecks.text(title, "title", 150);
        String cleanDescription = InputChecks.text(description, "description", 2000);
        Set<String> cleanTags = InputChecks.tags(tags);
        OrganizerProfile organizer = owner(ownerId);
        shift.setTitle(cleanTitle);
        shift.setDescription(cleanDescription);
        shift.setTags(cleanTags);
        shift.setOwner(organizer);
    }

    private VolunteerShiftResponse response(VolunteerShift shift) {
        return new VolunteerShiftResponse(shift.getId(), shift.getTitle(), shift.getDescription(),
                new TreeSet<>(shift.getTags()), shift.getOwner().getId());
    }
}
