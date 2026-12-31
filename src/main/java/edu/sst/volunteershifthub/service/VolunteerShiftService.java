package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.*;
import edu.sst.volunteershifthub.entity.*;
import edu.sst.volunteershifthub.exception.*;
import edu.sst.volunteershifthub.repository.*;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class VolunteerShiftService {
    private final VolunteerShiftRepository repository;
    private final OrganizerProfileRepository profiles;
    private final InputChecks checks;
    private final DatabasePages pages;

    public VolunteerShiftService(VolunteerShiftRepository repository, OrganizerProfileRepository profiles,
                                 InputChecks checks, DatabasePages pages) {
        this.repository = repository;
        this.checks = checks;
        this.pages = pages;
        this.profiles = profiles;
    }

    @Transactional
    public VolunteerShiftResponse create(VolunteerShiftCreateRequest request) {
        checks.body(request);
        VolunteerShift shift = new VolunteerShift();
        apply(shift, request.title(), request.description(), request.tags(), request.ownerId());
        return response(repository.save(shift));
    }

    public VolunteerShiftPageResponse findAll(int page, int size) {
        return VolunteerShiftPageResponse.from(pages.read(InputChecks.page(page, size), repository::findAll,
                VolunteerShift.class, VolunteerShiftRepository.ALL, Map.of()).map(this::response));
    }

    public VolunteerShiftResponse findById(Long id) { return response(require(id)); }

    @Transactional
    public VolunteerShiftResponse replace(Long id, VolunteerShiftReplaceRequest request) {
        checks.body(request);
        VolunteerShift shift = require(id);
        apply(shift, request.title(), request.description(), request.tags(), request.ownerId());
        return response(repository.save(shift));
    }

    @Transactional
    public VolunteerShiftResponse patch(Long id, VolunteerShiftPatchRequest request) {
        checks.body(request);
        VolunteerShift shift = require(id);
        if (request.title() != null) {
            shift.setTitle(request.title());
        }
        if (request.description() != null) {
            shift.setDescription(request.description());
        }
        if (request.tags() != null) {
            shift.setTags(InputChecks.tags(request.tags()));
        }
        if (request.ownerId() != null) {
            shift.setOwner(owner(request.ownerId()));
        }
        return response(shift);
    }

    public VolunteerShiftPageResponse searchByTag(String tag, int page, int size) {
        String cleanTag = InputChecks.tag(tag);
        return VolunteerShiftPageResponse.from(pages.read(InputChecks.page(page, size),
                pageable -> repository.findDistinctByTag(cleanTag, pageable),
                VolunteerShift.class, VolunteerShiftRepository.TAGGED, Map.of("tag", cleanTag)).map(this::response));
    }

    public VolunteerShiftPageResponse findByOwnerId(Long ownerId, int page, int size) {
        owner(ownerId);
        return VolunteerShiftPageResponse.from(pages.read(InputChecks.page(page, size),
                pageable -> repository.findByOwner_Id(ownerId, pageable),
                VolunteerShift.class, VolunteerShiftRepository.OWNED, Map.of("ownerId", ownerId)).map(this::response));
    }

    private VolunteerShift require(Long id) {
        return repository.findById(InputChecks.id(id, "id")).orElseThrow(() -> new VolunteerShiftNotFoundException(id));
    }

    private OrganizerProfile owner(Long id) {
        return profiles.findById(InputChecks.id(id, "ownerId")).orElseThrow(() -> new OrganizerProfileNotFoundException(id));
    }

    private void apply(VolunteerShift shift, String title, String description, List<String> tags, Long ownerId) {
        shift.setOwner(owner(ownerId));
        shift.setTitle(title);
        shift.setDescription(description);
        shift.setTags(InputChecks.tags(tags));
    }

    private VolunteerShiftResponse response(VolunteerShift shift) {
        return new VolunteerShiftResponse(shift.getId(), shift.getTitle(), shift.getDescription(),
                new TreeSet<>(shift.getTags()), shift.getOwner().getId());
    }
}
