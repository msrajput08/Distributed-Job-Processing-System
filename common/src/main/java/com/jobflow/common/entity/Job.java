package com.jobflow.common.entity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="jobs")
public class Job {
 public enum Status { SCHEDULED, QUEUED, PROCESSING, COMPLETED, RETRYING, FAILED, CANCELLED, DEAD_LETTER }
 public enum Priority { LOW, NORMAL, HIGH }
 public enum Type { CSV_SUMMARY, TEXT_ANALYSIS, JSON_TRANSFORM, SHA256, AGGREGATE }
 @Id public UUID id;
 @Column(nullable=false) public UUID ownerId;
 @Enumerated(EnumType.STRING) @Column(nullable=false) public Type type;
 @Enumerated(EnumType.STRING) @Column(nullable=false) public Priority priority;
 @Enumerated(EnumType.STRING) @Column(nullable=false) public Status status;
 @Column(nullable=false,columnDefinition="text") public String payload;
 @Column(columnDefinition="text") public String result;
 @Column(columnDefinition="text") public String error;
 public int attempts;
 public int maxRetries;
 @Column(nullable=false) public Instant createdAt;
 @Column(nullable=false) public Instant updatedAt;
 @Column(nullable=false) public Instant dueAt;
 public Instant publishedAt;
 public Instant startedAt;
 public Instant finishedAt;
 public Instant leaseUntil;
 public UUID executionToken;
 public String workerId;
 public Long durationMs;
 @Version public long version;
}