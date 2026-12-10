package com.jobflow.producer.service;
import com.jobflow.common.entity.Job;
import com.jobflow.common.repository.*;
import com.jobflow.common.service.JobLifecycle;
import com.jobflow.producer.dto.JobDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class JobServiceTest {
 JobRepository jobs=mock(JobRepository.class);JobEventRepository events=mock(JobEventRepository.class);JobLifecycle lifecycle=mock(JobLifecycle.class);
 JobService service=new JobService(jobs,events,lifecycle);UUID owner=UUID.randomUUID();
 @Test void create() throws Exception {var dto=new JobDto.Submit(Job.Type.SHA256,Job.Priority.HIGH,new ObjectMapper().readTree("{\"text\":\"abc\"}"),null,2);var result=service.submit(new JobService.Actor(owner,false),dto);assertEquals(Job.Status.QUEUED,result.status());assertEquals(2,result.maxRetries());verify(jobs).saveAndFlush(any(Job.class));}
 @Test void ownership(){Job job=new Job();job.id=UUID.randomUUID();job.ownerId=owner;when(jobs.findById(job.id)).thenReturn(Optional.of(job));var e=assertThrows(ResponseStatusException.class,()->service.detail(new JobService.Actor(UUID.randomUUID(),false),job.id));assertEquals(404,e.getStatusCode().value());}
 @Test void validation() throws Exception {var dto=new JobDto.Submit(Job.Type.SHA256,Job.Priority.HIGH,new ObjectMapper().readTree("{}"),null,2);assertThrows(IllegalArgumentException.class,()->service.submit(new JobService.Actor(owner,false),dto));verifyNoInteractions(jobs);}
}