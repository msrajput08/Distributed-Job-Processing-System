package com.jobflow.producer.service;
import com.jobflow.common.entity.*;
import com.jobflow.common.repository.*;
import com.jobflow.common.service.*;
import com.jobflow.producer.dto.JobDto;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import static com.jobflow.common.entity.Job.Status.*;
@Service
public class JobService {
 private final JobRepository jobs;private final JobEventRepository events;private final JobLifecycle lifecycle;
 public JobService(JobRepository jobs,JobEventRepository events,JobLifecycle lifecycle){this.jobs=jobs;this.events=events;this.lifecycle=lifecycle;}
 public record Actor(UUID id,boolean admin){}
 @Transactional public JobDto.View submit(Actor actor,JobDto.Submit dto){
  JobHandlers.validateShape(dto.type(),dto.payload());
  Instant now=Instant.now();Job j=new Job();j.id=UUID.randomUUID();j.ownerId=actor.id();j.type=dto.type();j.priority=dto.priority();j.payload=dto.payload().toString();j.maxRetries=dto.maxRetries()==null?3:dto.maxRetries();j.createdAt=now;j.updatedAt=now;j.dueAt=dto.scheduledAt()!=null&&dto.scheduledAt().isAfter(now)?dto.scheduledAt():now;j.status=j.dueAt.isAfter(now)?SCHEDULED:QUEUED;
  jobs.saveAndFlush(j);lifecycle.event(j,"Job submitted");return JobDto.View.of(j);
 }
 private Job accessible(Actor actor,UUID id,boolean lock){
  Job j=(lock?jobs.lock(id):jobs.findById(id)).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Job not found"));
  if(!actor.admin()&&!j.ownerId.equals(actor.id()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Job not found");return j;
 }
 @Transactional(readOnly=true) public Page<JobDto.View> list(Actor a,Job.Status status,Job.Type type,String query,String order,int page,int size){
  String prefix=query.strip().toLowerCase(Locale.ROOT);
  if(!prefix.matches("[0-9a-f-]{0,36}"))throw new IllegalArgumentException("Search must be a UUID prefix");
  Sort.Direction direction=switch(order){case "newest"->Sort.Direction.DESC;case "oldest"->Sort.Direction.ASC;default->throw new IllegalArgumentException("Invalid sort");};
  return jobs.search(a.admin(),a.id(),status,type,prefix,PageRequest.of(page,size,Sort.by(direction,"createdAt","id"))).map(JobDto.View::of);
 }
 @Transactional(readOnly=true) public Map<String,Object> detail(Actor a,UUID id){Job j=accessible(a,id,false);return Map.of("job",JobDto.View.of(j),"history",events.findByJobIdOrderByIdAsc(id));}
 @Transactional public JobDto.View cancel(Actor a,UUID id){
  Job j=accessible(a,id,true);if(!JobLifecycle.allowed(j.status,CANCELLED))throw new ResponseStatusException(HttpStatus.CONFLICT,"Job cannot be cancelled in its current state");lifecycle.move(j,CANCELLED,"Cancelled by user");return JobDto.View.of(j);
 }
 @Transactional public JobDto.View replay(Actor a,UUID id){
  Job j=accessible(a,id,true);if(j.status!=FAILED&&j.status!=DEAD_LETTER)throw new ResponseStatusException(HttpStatus.CONFLICT,"Only failed or dead-letter jobs can be replayed");
  j.attempts=0;j.dueAt=Instant.now();j.publishedAt=null;j.error=null;j.result=null;j.durationMs=null;j.startedAt=null;j.finishedAt=null;j.workerId=null;lifecycle.move(j,QUEUED,"Manual replay");return JobDto.View.of(j);
 }
 @Transactional(readOnly=true) public List<Map<String,Object>> history(Actor a){
  var today=java.time.LocalDate.now(java.time.ZoneOffset.UTC);var first=today.minusDays(13);
  Map<String,Map<String,Object>> days=new LinkedHashMap<>();
  for(int i=0;i<14;i++){String day=first.plusDays(i).toString();Map<String,Object> row=new LinkedHashMap<>();row.put("date",day);row.put("completed",0L);row.put("deadLetter",0L);days.put(day,row);}
  for(Object[] row:jobs.executionHistory(a.admin(),a.id(),first.atStartOfDay(java.time.ZoneOffset.UTC).toInstant())){
   var day=days.get(row[0].toString());if(day!=null)day.put("COMPLETED".equals(row[1].toString())?"completed":"deadLetter",((Number)row[2]).longValue());
  }
  return new ArrayList<>(days.values());
 }
 @Transactional(readOnly=true) public Map<String,Object> stats(Actor a){
  Map<String,Long> counts=new LinkedHashMap<>();for(Job.Status s:Job.Status.values())counts.put(s.name(),0L);
  for(Object[] row:jobs.counts(a.admin(),a.id()))counts.put(row[0].toString(),((Number)row[1]).longValue());
  long total=counts.values().stream().mapToLong(Long::longValue).sum(),done=counts.get("COMPLETED"),failed=counts.get("FAILED")+counts.get("DEAD_LETTER");
  Double avg=jobs.average(a.admin(),a.id(),COMPLETED);
  return Map.of("counts",counts,"total",total,"completed",done,"failed",failed,"pending",counts.get("QUEUED")+counts.get("SCHEDULED")+counts.get("RETRYING"),"running",counts.get("PROCESSING"),"successRate",done+failed==0?0:100.0*done/(done+failed),"averageExecutionMs",avg==null?0:avg);
 }
}