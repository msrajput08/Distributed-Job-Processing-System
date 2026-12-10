package com.jobflow.common.service;
import com.jobflow.common.entity.Job;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.*;
@Component
public class Streams {
 public static final String GROUP="jobflow-workers";
 private final StringRedisTemplate redis;
 public Streams(StringRedisTemplate redis){this.redis=redis;}
 public static String key(Job.Priority p){return "jobflow:jobs:"+p.name().toLowerCase(Locale.ROOT);}
 public void ensure(Job.Priority p){
  try{redis.execute((RedisCallback<Object>) c->c.streamCommands().xGroupCreate(bytes(key(p)),GROUP,ReadOffset.from("0"),true));}
  catch(RuntimeException e){if(!allMessages(e).contains("BUSYGROUP"))throw e;}
 }
 private static String allMessages(Throwable t){StringBuilder b=new StringBuilder();while(t!=null){b.append(t.getMessage());t=t.getCause();}return b.toString();}
 private static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
 public void publish(UUID id,Job.Priority p){redis.opsForStream().add(key(p),Map.of("jobId",id.toString()));}
 public void publishDeadLetter(UUID id){redis.opsForStream().add("jobflow:dead-letter",Map.of("jobId",id.toString()));}
 public void ack(String key,RecordId id){redis.opsForStream().acknowledge(key,GROUP,id);redis.opsForStream().delete(key,id);}
}