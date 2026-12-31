package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.dto.OrganizerProfileCreateRequest;
import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.exception.DuplicateOrganizerProfileEmailException;
import edu.sst.volunteershifthub.exception.InvalidRequestException;
import edu.sst.volunteershifthub.repository.DatabasePages;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.sql.SQLException;
import java.util.List;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrganizerProfileServiceTest {
    private static final ValidatorFactory validators = Validation.buildDefaultValidatorFactory();
    private final OrganizerProfileRepository repository = mock(OrganizerProfileRepository.class);
    private final OrganizerProfileService service = new OrganizerProfileService(repository,
            new InputChecks(validators.getValidator()), mock(DatabasePages.class));
    private final OrganizerProfileCreateRequest valid =
            new OrganizerProfileCreateRequest("River team", "a@example.test", "Restore rivers", List.of());

    @AfterAll
    static void closeValidator() { validators.close(); }

    @Test
    void directServiceCallsValidateBeforeWriting() {
        var invalid = new OrganizerProfileCreateRequest(" x ", "bad", " ", List.of());
        assertThatThrownBy(() -> service.create(invalid)).isInstanceOfSatisfying(InvalidRequestException.class,
                ex -> assertThat(ex.getErrors())
                        .containsKeys("organizationName", "email", "mission"));
        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ukr35wjfastsdsqhvxlsbbwdfk4", "ux_organizer_profiles_lower_email"})
    void concurrentEmailConflictAtFlushIsTranslated(String constraint) {
        when(repository.saveAndFlush(any(OrganizerProfile.class))).thenThrow(duplicateKey(constraint));
        assertThatThrownBy(() -> service.create(valid)).isInstanceOf(DuplicateOrganizerProfileEmailException.class);
    }

    @Test
    void unrelatedIntegrityFailureReachesUnexpectedErrorHandler() {
        var failure = duplicateKey("organizer_profiles_pkey");
        when(repository.saveAndFlush(any(OrganizerProfile.class))).thenThrow(failure);
        assertThatThrownBy(() -> service.create(valid)).isSameAs(failure);
    }

    private DataIntegrityViolationException duplicateKey(String constraint) {
        return new DataIntegrityViolationException("Write failed",
                new ConstraintViolationException("Unique violation", new SQLException("Unique violation", "23505"),
                        constraint));
    }
}
