package com.jobflow.producer.security;
import com.jobflow.common.entity.Account;
import com.jobflow.common.repository.AccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.*;
@Configuration
public class AdminBootstrap {
 @Bean ApplicationRunner admin(AccountRepository repo,PasswordEncoder encoder,@Value("${jobflow.admin-email}") String email,@Value("${jobflow.admin-password}") String password){
  return args->{if(email.isBlank()&&password.isBlank())return;if(email.isBlank()||password.length()<12||password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new IllegalArgumentException("Configure admin email and 12–72 byte password");
   String normalized=email.strip().toLowerCase(Locale.ROOT);
   if(repo.findByEmail(normalized).isEmpty()){Account a=new Account();a.id=UUID.randomUUID();a.email=normalized;a.role="ADMIN";a.passwordHash=encoder.encode(password);repo.saveAndFlush(a);}
  };
 }
}