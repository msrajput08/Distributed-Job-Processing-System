package com.jobflow.producer.dto;
import com.jobflow.common.entity.Job;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.UUID;
public final class JobDto {
 private JobDto(){}
 public record Submit(@NotNull Job.Type type,@NotNull Job.Priority priority,@NotNull JsonNode payload,Instant scheduledAt,@Min(0) @Max(10) Integer maxRetries){}
 public record View(UUID id,Job.Type type,Job.Priority priority,Job.Status status,String payload,String result,String error,int attempts,int maxRetries,Instant createdAt,Instant dueAt,Instant updatedAt,Instant startedAt,Instant finishedAt,String workerId,Long durationMs){
  public static View of(Job j){return new View(j.id,j.type,j.priority,j.status,j.payload,j.result,j.error,j.attempts,j.maxRetries,j.createdAt,j.dueAt,j.updatedAt,j.startedAt,j.finishedAt,j.workerId,j.durationMs);}
 }
}