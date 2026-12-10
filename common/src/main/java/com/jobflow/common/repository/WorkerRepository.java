package com.jobflow.common.repository;
import com.jobflow.common.entity.WorkerInfo;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
public interface WorkerRepository extends JpaRepository<WorkerInfo,String> {
 @Modifying @Query(value="insert into workers(id,heartbeat,successful,failed) values (:id,:now,0,0) on conflict(id) do update set heartbeat=excluded.heartbeat",nativeQuery=true) int upsertHeartbeat(@Param("id") String id,@Param("now") Instant now);
 @Modifying @Query("update WorkerInfo w set w.heartbeat=:now where w.id=:id") int heartbeat(@Param("id") String id,@Param("now") Instant now);
 @Modifying @Query("update WorkerInfo w set w.successful=w.successful+1 where w.id=:id") int success(@Param("id") String id);
 @Modifying @Query("update WorkerInfo w set w.failed=w.failed+1 where w.id=:id") int failure(@Param("id") String id);
}