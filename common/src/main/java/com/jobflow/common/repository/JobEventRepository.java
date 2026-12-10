package com.jobflow.common.repository;
import com.jobflow.common.entity.JobEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface JobEventRepository extends JpaRepository<JobEvent,Long> { List<JobEvent> findByJobIdOrderByIdAsc(UUID jobId); }