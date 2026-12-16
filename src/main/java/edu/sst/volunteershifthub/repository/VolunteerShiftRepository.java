package edu.sst.volunteershifthub.repository;

import edu.sst.volunteershifthub.entity.VolunteerShift;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface VolunteerShiftRepository extends JpaRepository<VolunteerShift, Long> {
    @Query("select distinct e from VolunteerShift e join e.tags t where lower(t) = lower(:tag)")
    List<VolunteerShift> findDistinctByTag(@Param("tag") String tag);
    List<VolunteerShift> findByOwner_Id(Long ownerId);
}
