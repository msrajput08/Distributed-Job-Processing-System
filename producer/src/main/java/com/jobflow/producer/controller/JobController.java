package com.jobflow.producer.controller;
import com.jobflow.common.entity.Job;
import com.jobflow.producer.dto.JobDto;
import com.jobflow.producer.service.JobService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/jobs") @Validated
public class JobController {
 private final JobService service; private final com.jobflow.common.repository.WorkerRepository workers;
 public JobController(JobService service,com.jobflow.common.repository.WorkerRepository workers){this.service=service;this.workers=workers;}
 @GetMapping("/worker-count") public Map<String,Long> workerCount(){return Map.of("active",workers.findAll().stream().filter(w->w.heartbeat.isAfter(java.time.Instant.now().minusSeconds(30))).count());}
 private JobService.Actor actor(Jwt jwt){return new JobService.Actor(UUID.fromString(jwt.getSubject()),jwt.getClaimAsStringList("role").contains("ADMIN"));}
 @PostMapping @ResponseStatus(HttpStatus.ACCEPTED) public JobDto.View submit(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody JobDto.Submit dto){return service.submit(actor(jwt),dto);}
 @GetMapping public Page<JobDto.View> list(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) Job.Status status,@RequestParam(required=false) Job.Type type,@RequestParam(defaultValue="") @Size(max=36) String query,@RequestParam(defaultValue="newest") String order,@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size){return service.list(actor(jwt),status,type,query,order,page,size);}
 @GetMapping("/history") public List<Map<String,Object>> history(@AuthenticationPrincipal Jwt jwt){return service.history(actor(jwt));}
 @GetMapping("/stats") public Map<String,Object> stats(@AuthenticationPrincipal Jwt jwt){return service.stats(actor(jwt));}
 @GetMapping("/{id}") public Map<String,Object> detail(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.detail(actor(jwt),id);}
 @PostMapping("/{id}/cancel") public JobDto.View cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.cancel(actor(jwt),id);}
 @PostMapping("/{id}/replay") public JobDto.View replay(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.replay(actor(jwt),id);}
}