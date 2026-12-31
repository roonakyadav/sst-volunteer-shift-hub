package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.*;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.exception.*;
import edu.sst.volunteershifthub.repository.DatabasePages;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrganizerProfileService {
    // The original Lab 02 mapping also has a Hibernate-generated unique constraint on email.
    private static final Set<String> EMAIL_CONSTRAINTS = Set.of(
            "ukr35wjfastsdsqhvxlsbbwdfk4", "ux_organizer_profiles_lower_email");

    private final OrganizerProfileRepository repository;
    private final InputChecks checks;
    private final DatabasePages pages;

    public OrganizerProfileService(OrganizerProfileRepository repository,
                                 InputChecks checks, DatabasePages pages) {
        this.repository = repository;
        this.checks = checks;
        this.pages = pages;
    }

    @Transactional
    public OrganizerProfileResponse create(OrganizerProfileCreateRequest request) {
        checks.body(request);
        OrganizerProfile profile = new OrganizerProfile();
        apply(profile, request.organizationName(), request.email(), request.mission(), request.causes());
        return save(profile);
    }

    public OrganizerProfilePageResponse findAll(int page, int size) {
        return OrganizerProfilePageResponse.from(pages.read(InputChecks.page(page, size), repository::findAll,
                OrganizerProfile.class, OrganizerProfileRepository.ALL, Map.of()).map(this::response));
    }

    public OrganizerProfileResponse findById(Long id) { return response(require(id)); }

    @Transactional
    public OrganizerProfileResponse replace(Long id, OrganizerProfileReplaceRequest request) {
        checks.body(request);
        OrganizerProfile profile = require(id);
        apply(profile, request.organizationName(), request.email(), request.mission(), request.causes());
        return save(profile);
    }

    @Transactional
    public OrganizerProfileResponse patch(Long id, OrganizerProfilePatchRequest request) {
        checks.body(request);
        OrganizerProfile profile = require(id);
        if (request.organizationName() != null) {
            profile.setOrganizationName(request.organizationName());
        }
        if (request.email() != null) {
            setEmail(profile, request.email());
        }
        if (request.mission() != null) {
            profile.setMission(request.mission());
        }
        if (request.causes() != null) {
            profile.setCauses(InputChecks.tags(request.causes()));
        }
        return save(profile);
    }

    public OrganizerProfilePageResponse searchByTag(String tag, int page, int size) {
        String cleanTag = InputChecks.tag(tag);
        return OrganizerProfilePageResponse.from(pages.read(InputChecks.page(page, size),
                pageable -> repository.findDistinctByTag(cleanTag, pageable),
                OrganizerProfile.class, OrganizerProfileRepository.TAGGED, Map.of("tag", cleanTag)).map(this::response));
    }

    private OrganizerProfile require(Long id) {
        return repository.findById(InputChecks.id(id, "id")).orElseThrow(() -> new OrganizerProfileNotFoundException(id));
    }

    private void apply(OrganizerProfile profile, String name, String email, String mission, List<String> causes) {
        setEmail(profile, email);
        profile.setOrganizationName(name);
        profile.setMission(mission);
        profile.setCauses(InputChecks.tags(causes));
    }

    private void setEmail(OrganizerProfile profile, String email) {
        String normalized = email.toLowerCase(Locale.ROOT);
        if (repository.findByEmailIgnoreCase(normalized)
                .filter(existing -> !Objects.equals(existing.getId(), profile.getId())).isPresent()) {
            throw new DuplicateOrganizerProfileEmailException();
        }
        profile.setEmail(normalized);
    }

    private OrganizerProfileResponse save(OrganizerProfile profile) {
        try {
            return response(repository.saveAndFlush(profile));
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())
                    && violation.getConstraintName() != null
                    && EMAIL_CONSTRAINTS.contains(violation.getConstraintName())) {
                throw new DuplicateOrganizerProfileEmailException();
            }
            throw ex;
        }
    }

    private OrganizerProfileResponse response(OrganizerProfile profile) {
        return new OrganizerProfileResponse(profile.getId(), profile.getOrganizationName(), profile.getEmail(),
                profile.getMission(), new TreeSet<>(profile.getCauses()));
    }
}
