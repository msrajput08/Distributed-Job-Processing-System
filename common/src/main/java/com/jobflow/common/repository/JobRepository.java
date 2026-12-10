package com.jobflow.common.repository;
import com.jobflow.common.entity.Job;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
public interface JobRepository extends JpaRepository<Job,UUID> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select j from Job j where j.id=:id")
 Optional<Job> lock(@Param("id") UUID id);
 @Query("select j from Job j where (:admin=true or j.ownerId=:owner) and (:status is null or j.status=:status) and (:type is null or j.type=:type) and (:query = '' or cast(j.id as string) like concat(:query,'%'))")
 Page<Job> search(@Param("admin") boolean admin,@Param("owner") UUID owner,@Param("status") Job.Status status,@Param("type") Job.Type type,@Param("query") String query,Pageable page);
 @Query("select j.id from Job j where ((j.status in :states and j.dueAt<=:now and (j.publishedAt is null or j.publishedAt<:stale)) or (j.status=:processing and j.leaseUntil<:now)) order by j.dueAt")
 List<UUID> dispatchable(@Param("states") Collection<Job.Status> states,@Param("processing") Job.Status processing,@Param("now") Instant now,@Param("stale") Instant stale,Pageable page);
 @Query("select j.id from Job j where j.status=:status and j.publishedAt is null order by j.updatedAt")
 List<UUID> unpublishedDeadLetters(@Param("status") Job.Status status,Pageable page);
 @Query("select j.status,count(j) from Job j where (:admin=true or j.ownerId=:owner) group by j.status")
 List<Object[]> counts(@Param("admin") boolean admin,@Param("owner") UUID owner);
 @Query(value="select cast(e.occurred_at at time zone 'UTC' as date), e.status, count(*) from job_events e join jobs j on j.id=e.job_id where (:admin=true or j.owner_id=:owner) and e.occurred_at>=:since and e.status in ('COMPLETED','DEAD_LETTER') group by 1,2 order by 1,2",nativeQuery=true)
 List<Object[]> executionHistory(@Param("admin") boolean admin,@Param("owner") UUID owner,@Param("since") Instant since);
 @Query("select avg(j.durationMs) from Job j where (:admin=true or j.ownerId=:owner) and j.status=:status")
 Double average(@Param("admin") boolean admin,@Param("owner") UUID owner,@Param("status") Job.Status status);
}