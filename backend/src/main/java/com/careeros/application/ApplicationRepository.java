package com.careeros.application;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.Repository;

interface ApplicationRepository extends Repository<JobApplication, UUID> {
    JobApplication saveAndFlush(JobApplication application);
    void delete(JobApplication application);
    Optional<JobApplication> findByUserIdAndId(UUID user, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from JobApplication a where a.userId=:user and a.id=:id")
    Optional<JobApplication> lock(UUID user, UUID id);

    String FILTER = """
        from JobApplication a where a.userId=:user
        and (locate(:q,lower(a.company))>0 or locate(:q,lower(a.jobTitle))>0
             or locate(:q,lower(coalesce(a.description,'')))>0)
        and (:location='' or lower(a.location)=:location)
        and (:employment='' or lower(a.employmentType)=:employment)
        """;

    @Query("select a " + FILTER + " and (:stage is null or a.status=:stage)")
    Page<JobApplication> search(UUID user, String q, String location, String employment, Stage stage, Pageable page);

    interface Count { Stage getStage(); long getTotal(); }

    @Query("select a.status as stage,count(a) as total " + FILTER + " group by a.status")
    List<Count> counts(UUID user, String q, String location, String employment);
}
