package com.jobflow.common.entity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="job_events")
public class JobEvent {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public UUID jobId;
 @Column(nullable=false) public Instant occurredAt;
 @Enumerated(EnumType.STRING) @Column(nullable=false) public Job.Status status;
 @Column(columnDefinition="text") public String message;
 public String workerId;
}