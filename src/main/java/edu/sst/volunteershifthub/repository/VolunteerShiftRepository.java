package edu.sst.volunteershifthub.repository;

import edu.sst.volunteershifthub.entity.VolunteerShift;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VolunteerShiftRepository extends JpaRepository<VolunteerShift, Long> {
    String ALL = "from VolunteerShift e";
    String TAGGED = ALL + " join e.tags t where lower(t) = lower(:tag)";
    String OWNED = ALL + " where e.owner.id = :ownerId";

    @Query(value = "select distinct e " + TAGGED,
            countQuery = "select count(distinct e.id) " + TAGGED)
    Page<VolunteerShift> findDistinctByTag(@Param("tag") String tag, Pageable pageable);

    Page<VolunteerShift> findByOwner_Id(Long ownerId, Pageable pageable);
}
