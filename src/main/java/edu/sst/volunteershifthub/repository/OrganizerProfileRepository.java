package edu.sst.volunteershifthub.repository;

import edu.sst.volunteershifthub.entity.OrganizerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface OrganizerProfileRepository extends JpaRepository<OrganizerProfile, Long> {
    @Query("select distinct e from OrganizerProfile e join e.causes t where lower(t) = lower(:tag)")
    List<OrganizerProfile> findDistinctByTag(@Param("tag") String tag);
    Optional<OrganizerProfile> findByEmailIgnoreCase(String email);
}
