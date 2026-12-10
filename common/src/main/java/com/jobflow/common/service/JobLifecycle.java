package com.jobflow.common.service;
import com.jobflow.common.entity.*;
import com.jobflow.common.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import static com.jobflow.common.entity.Job.Status.*;
@Service
public class JobLifecycle {
 private final JobRepository jobs; private final JobEventRepository events; private final WorkerRepository workers;
 public JobLifecycle(JobRepository jobs,JobEventRepository events,WorkerRepository workers){this.jobs=jobs;this.events=events;this.workers=workers;}
 public static boolean allowed(Job.Status from,Job.Status to){
  return switch(from){
   case SCHEDULED,RETRYING -> to==QUEUED || to==CANCELLED;
   case QUEUED -> to==PROCESSING || to==CANCELLED;
   case PROCESSING -> to==COMPLETED || to==FAILED || to==RETRYING || to==DEAD_LETTER;
   case FAILED -> to==QUEUED || to==DEAD_LETTER;
   case DEAD_LETTER -> to==QUEUED;
   default -> false;
  };
 }
 public void event(Job j,String message){JobEvent e=new JobEvent();e.jobId=j.id;e.occurredAt=Instant.now();e.status=j.status;e.message=message;e.workerId=j.workerId;events.save(e);}
 public void move(Job j,Job.Status to,String message){if(!allowed(j.status,to))throw new IllegalStateException("Invalid transition "+j.status+" -> "+to);j.status=to;j.updatedAt=Instant.now();event(j,message);}
 public record Claim(UUID id,UUID token,Job.Type type,String payload){}
 @Transactional public Optional<Claim> claim(UUID id,String worker){
  Job j=jobs.lock(id).orElse(null);Instant now=Instant.now();
  if(j==null || j.status!=QUEUED || j.dueAt.isAfter(now))return Optional.empty();
  j.attempts++;j.workerId=worker;j.executionToken=UUID.randomUUID();j.startedAt=now;j.leaseUntil=now.plusSeconds(120);move(j,PROCESSING,"Attempt "+j.attempts);
  return Optional.of(new Claim(j.id,j.executionToken,j.type,j.payload));
 }
 @Transactional public boolean finish(Claim c,String result,String error){
  Job j=jobs.lock(c.id()).orElse(null);
  if(j==null || j.status!=PROCESSING || !Objects.equals(j.executionToken,c.token()))return false;
  Instant now=Instant.now();j.durationMs=Duration.between(j.startedAt,now).toMillis();j.finishedAt=now;j.leaseUntil=null;j.executionToken=null;
  if(error==null){j.result=result;j.error=null;move(j,COMPLETED,"Execution completed");workers.success(j.workerId);}
  else{workers.failure(j.workerId);fail(j,error,now);}
  return true;
 }
 private void fail(Job j,String error,Instant now){
  j.error=error;j.publishedAt=null;j.leaseUntil=null;j.executionToken=null;j.finishedAt=now;
  if(j.attempts<=j.maxRetries){j.dueAt=now.plusSeconds(Math.min(300,5L << Math.min(6,Math.max(0,j.attempts-1))));move(j,RETRYING,error);}
  else {move(j,FAILED,error);move(j,DEAD_LETTER,"Retry budget exhausted");}
 }
 @Transactional public Optional<Job.Priority> prepare(UUID id){
  Job j=jobs.lock(id).orElse(null);Instant now=Instant.now();
  if(j==null)return Optional.empty();
  if(j.status==PROCESSING && j.leaseUntil!=null && j.leaseUntil.isBefore(now)){workers.failure(j.workerId);fail(j,"Worker lease expired",now);return Optional.empty();}
  if(j.dueAt.isAfter(now)|| (j.publishedAt!=null && j.publishedAt.isAfter(now.minusSeconds(60))))return Optional.empty();
  if(j.status==SCHEDULED||j.status==RETRYING)move(j,QUEUED,"Ready for dispatch");
  return j.status==QUEUED?Optional.of(j.priority):Optional.empty();
 }
 @Transactional public void published(UUID id){jobs.lock(id).filter(j->j.status==QUEUED).ifPresent(j->j.publishedAt=Instant.now());}
 @Transactional public void markDeadLetterPublished(UUID id){jobs.lock(id).filter(j->j.status==DEAD_LETTER).ifPresent(j->j.publishedAt=Instant.now());}
 @Transactional public void heartbeat(String id){workers.upsertHeartbeat(id,Instant.now());}
}