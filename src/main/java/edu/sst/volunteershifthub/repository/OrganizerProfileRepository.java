package edu.sst.volunteershifthub.repository;

import edu.sst.volunteershifthub.entity.OrganizerProfile;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizerProfileRepository extends JpaRepository<OrganizerProfile, Long> {
    String ALL = "from OrganizerProfile e";
    String TAGGED = ALL + " join e.causes t where lower(t) = lower(:tag)";

    @Query(value = "select distinct e " + TAGGED,
            countQuery = "select count(distinct e.id) " + TAGGED)
    Page<OrganizerProfile> findDistinctByTag(@Param("tag") String tag, Pageable pageable);

    Optional<OrganizerProfile> findByEmailIgnoreCase(String email);
}
