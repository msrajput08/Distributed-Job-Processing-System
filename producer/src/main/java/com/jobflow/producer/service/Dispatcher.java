package com.jobflow.producer.service;
import com.jobflow.common.entity.Job;
import com.jobflow.common.repository.JobRepository;
import com.jobflow.common.service.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.*;
import java.time.Instant;
import java.util.*;
@Component
public class Dispatcher {
 private static final Logger log=LoggerFactory.getLogger(Dispatcher.class);
 private final JobRepository jobs;private final JobLifecycle lifecycle;private final Streams streams;
 public Dispatcher(JobRepository jobs,JobLifecycle lifecycle,Streams streams){this.jobs=jobs;this.lifecycle=lifecycle;this.streams=streams;}
 @Scheduled(fixedDelay=1000) public void dispatch(){
  for(UUID id:jobs.unpublishedDeadLetters(Job.Status.DEAD_LETTER,PageRequest.of(0,100))){
   try{streams.publishDeadLetter(id);lifecycle.markDeadLetterPublished(id);}
   catch(RuntimeException e){log.warn("DLQ publication deferred for {}: {}",id,e.getMessage());}
  }
  Instant now=Instant.now();
  for(UUID id:jobs.dispatchable(List.of(Job.Status.QUEUED,Job.Status.SCHEDULED,Job.Status.RETRYING),Job.Status.PROCESSING,now,now.minusSeconds(60),PageRequest.of(0,100))){
   try{lifecycle.prepare(id).ifPresent(p->{streams.ensure(p);streams.publish(id,p);lifecycle.published(id);});}
   catch(RuntimeException e){log.warn("Dispatch deferred for job {}: {}",id,e.getMessage());}
  }
 }
}