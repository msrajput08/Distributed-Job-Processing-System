package com.jobflow.producer.controller;
import com.jobflow.common.repository.WorkerRepository;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;
@RestController @RequestMapping("/api/workers")
public class WorkerController {
 private final WorkerRepository workers;
 public WorkerController(WorkerRepository workers){this.workers=workers;}
 public record View(String id,Instant heartbeat,boolean active,long processed,long successful,long failed){}
 @GetMapping public List<View> list(){return workers.findAll().stream().map(w->new View(w.id,w.heartbeat,w.heartbeat.isAfter(Instant.now().minusSeconds(30)),w.successful+w.failed,w.successful,w.failed)).toList();}
}