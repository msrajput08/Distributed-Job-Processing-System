package com.jobflow.common.service;
import com.jobflow.common.entity.Job;
import com.jobflow.common.repository.*;
import org.junit.jupiter.api.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.jobflow.common.entity.Job.Status.*;
class JobLifecycleTest {
 JobRepository jobs=mock(JobRepository.class);JobEventRepository events=mock(JobEventRepository.class);WorkerRepository workers=mock(WorkerRepository.class);
 JobLifecycle service=new JobLifecycle(jobs,events,workers);Job j;
 @BeforeEach void init(){j=new Job();j.id=UUID.randomUUID();j.status=QUEUED;j.type=Job.Type.SHA256;j.priority=Job.Priority.NORMAL;j.payload="{}";j.dueAt=Instant.now().minusSeconds(1);j.maxRetries=1;when(jobs.lock(j.id)).thenReturn(Optional.of(j));}
 @Test void states(){assertTrue(JobLifecycle.allowed(QUEUED,PROCESSING));assertFalse(JobLifecycle.allowed(COMPLETED,QUEUED));assertFalse(JobLifecycle.allowed(PROCESSING,CANCELLED));assertTrue(JobLifecycle.allowed(FAILED,DEAD_LETTER));}
 @Test void duplicate(){var first=service.claim(j.id,"worker1").orElseThrow();assertTrue(service.claim(j.id,"worker2").isEmpty());assertTrue(service.finish(first,"{}",null));assertFalse(service.finish(first,"{}",null));assertEquals(COMPLETED,j.status);verify(workers,times(1)).success("worker1");}
 @Test void retryAndDeadLetter(){var first=service.claim(j.id,"w").orElseThrow();service.finish(first,null,"bad input");assertEquals(RETRYING,j.status);assertTrue(j.dueAt.isAfter(Instant.now()));j.dueAt=Instant.now().minusSeconds(1);service.prepare(j.id);var second=service.claim(j.id,"w").orElseThrow();service.finish(second,null,"bad again");assertEquals(DEAD_LETTER,j.status);assertEquals(2,j.attempts);}
 @Test void abandonedLease(){var first=service.claim(j.id,"w").orElseThrow();j.leaseUntil=Instant.now().minusSeconds(1);assertTrue(service.prepare(j.id).isEmpty());assertEquals(RETRYING,j.status);assertFalse(service.finish(first,"{}",null));}
 @Test void scheduledNotDue(){j.status=SCHEDULED;j.dueAt=Instant.now().plusSeconds(60);assertTrue(service.prepare(j.id).isEmpty());assertEquals(SCHEDULED,j.status);}
 @Test void cancelledNotClaimed(){j.status=CANCELLED;assertTrue(service.claim(j.id,"w").isEmpty());}
}