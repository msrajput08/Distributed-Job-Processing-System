package com.jobflow.common.entity;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="workers")
public class WorkerInfo {
 @Id public String id;
 @Column(nullable=false) public Instant heartbeat;
 public long successful;
 public long failed;
}