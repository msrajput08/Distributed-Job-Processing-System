package com.jobflow.worker;
import com.jobflow.common.entity.Job;
import com.jobflow.common.service.*;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
@Component
public class WorkerLoop {
 private static final Logger log=LoggerFactory.getLogger(WorkerLoop.class);
 private final String id=System.getenv().getOrDefault("HOSTNAME","local")+"-"+UUID.randomUUID();
 private final StringRedisTemplate redis;private final Streams streams;private final JobLifecycle lifecycle;private final JobHandlers handlers;private final int concurrency;
 private ExecutorService pool;
 public WorkerLoop(StringRedisTemplate redis,Streams streams,JobLifecycle lifecycle,JobHandlers handlers,@Value("${jobflow.concurrency}") int concurrency){
  this.redis=redis;this.streams=streams;this.lifecycle=lifecycle;this.handlers=handlers;if(concurrency<1||concurrency>16)throw new IllegalArgumentException("Worker concurrency must be 1–16");this.concurrency=concurrency;
 }
 @PostConstruct void start(){pool=Executors.newFixedThreadPool(concurrency);for(int i=0;i<concurrency;i++){String consumer=id+"-"+i;pool.submit(()->loop(consumer));}}
 @PreDestroy void stop(){pool.shutdownNow();}
 @Scheduled(fixedDelay=5000) public void heartbeat(){lifecycle.heartbeat(id);}
 private void loop(String consumer){
  while(!Thread.currentThread().isInterrupted()){
   try{
    lifecycle.heartbeat(id);
    boolean worked=false;
    for(Job.Priority priority:List.of(Job.Priority.HIGH,Job.Priority.NORMAL,Job.Priority.LOW)){
     streams.ensure(priority);String key=Streams.key(priority);
     var pending=redis.opsForStream().pending(key,Streams.GROUP,Range.unbounded(),20);
     if(pending!=null)for(PendingMessage msg:pending){
      if(msg.getElapsedTimeSinceLastDelivery().compareTo(Duration.ofSeconds(130))>=0){
       var claimed=redis.opsForStream().claim(key,Streams.GROUP,consumer,Duration.ofSeconds(130),msg.getId());
       if(claimed!=null)for(var item:claimed){process(key,item);worked=true;}
      }
     }
     var records=redis.opsForStream().read(Consumer.from(Streams.GROUP,consumer),StreamReadOptions.empty().count(1),StreamOffset.create(key,ReadOffset.lastConsumed()));
     if(records!=null&&!records.isEmpty()){for(var record:records)process(key,record);worked=true;break;}
    }
    if(!worked)Thread.sleep(300);
   }catch(InterruptedException e){Thread.currentThread().interrupt();}
    catch(Exception e){log.warn("Worker {} polling error: {}",id,e.getMessage());try{Thread.sleep(1000);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();}}
  }
 }
 private void process(String key,MapRecord<String,Object,Object> record){
  UUID jobId;
  try{jobId=UUID.fromString(String.valueOf(record.getValue().get("jobId")));}catch(IllegalArgumentException e){log.warn("Ignoring malformed message {}",record.getId());streams.ack(key,record.getId());return;}
  var claim=lifecycle.claim(jobId,id);
  if(claim.isPresent()){
   String result=null,error=null;
   try{result=handlers.execute(claim.get().type(),claim.get().payload());}catch(Exception e){error=e.getClass().getSimpleName()+": "+Objects.toString(e.getMessage(),"Execution failed");if(error.length()>2000)error=error.substring(0,2000);}
   lifecycle.finish(claim.get(),result,error);
  }
  streams.ack(key,record.getId());
 }
}