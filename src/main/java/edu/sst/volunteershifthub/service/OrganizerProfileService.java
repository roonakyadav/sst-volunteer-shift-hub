package edu.sst.volunteershifthub.service;


import edu.sst.volunteershifthub.dto.*;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class OrganizerProfileService {
    private final OrganizerProfileRepository repository;

    public OrganizerProfileService(OrganizerProfileRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public OrganizerProfileResponse create(OrganizerProfileCreateRequest request) {
        OrganizerProfile profile = new OrganizerProfile();
        apply(profile, request.organizationName(), request.email(), request.mission(), request.causes());
        return save(profile);
    }

    public List<OrganizerProfileResponse> findAll() {
        return repository.findAll().stream().map(this::response).toList();
    }

    public OrganizerProfileResponse findById(Long id) { return response(require(id)); }

    @Transactional
    public OrganizerProfileResponse replace(Long id, OrganizerProfileReplaceRequest request) {
        OrganizerProfile profile = require(id);
        apply(profile, request.organizationName(), request.email(), request.mission(), request.causes());
        return save(profile);
    }

    @Transactional
    public OrganizerProfileResponse patch(Long id, OrganizerProfilePatchRequest request) {
        OrganizerProfile profile = require(id);
        apply(profile,
                request.organizationName() == null ? profile.getOrganizationName() : request.organizationName(),
                request.email() == null ? profile.getEmail() : request.email(),
                request.mission() == null ? profile.getMission() : request.mission(),
                request.causes() == null ? Set.copyOf(profile.getCauses()) : request.causes());
        return save(profile);
    }

    public List<OrganizerProfileResponse> searchByTag(String tag) {
        return repository.findDistinctByTag(InputChecks.text(tag, "tag", 100)).stream().map(this::response).toList();
    }

    private OrganizerProfile require(Long id) {
        return repository.findById(InputChecks.id(id)).orElseThrow(() -> InputChecks.missing("Profile"));
    }

    private void apply(OrganizerProfile profile, String name, String email, String mission, Set<String> causes) {
        String cleanName = InputChecks.text(name, "organizationName", 120);
        String cleanEmail = InputChecks.email(email);
        String cleanMission = InputChecks.text(mission, "mission", 2000);
        Set<String> cleanCauses = InputChecks.tags(causes);
        repository.findByEmailIgnoreCase(cleanEmail).filter(existing -> !Objects.equals(existing.getId(), profile.getId()))
                .ifPresent(existing -> { throw conflict(); });
        profile.setOrganizationName(cleanName);
        profile.setEmail(cleanEmail);
        profile.setMission(cleanMission);
        profile.setCauses(cleanCauses);
    }

    private OrganizerProfileResponse save(OrganizerProfile profile) {
        try {
            return response(repository.saveAndFlush(profile));
        } catch (DataIntegrityViolationException ex) {
            throw conflict();
        }
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Contact email already exists");
    }

    private OrganizerProfileResponse response(OrganizerProfile profile) {
        return new OrganizerProfileResponse(profile.getId(), profile.getOrganizationName(), profile.getEmail(),
                profile.getMission(), new TreeSet<>(profile.getCauses()));
    }
}
