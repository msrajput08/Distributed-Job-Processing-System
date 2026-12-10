package com.jobflow.producer.controller;
import com.jobflow.common.entity.Account;
import com.jobflow.common.repository.AccountRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final AccountRepository accounts;private final PasswordEncoder passwords;private final JwtEncoder encoder;
 public AuthController(AccountRepository accounts,PasswordEncoder passwords,JwtEncoder encoder){this.accounts=accounts;this.passwords=passwords;this.encoder=encoder;}
 public record Credentials(@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(min=8,max=72) String password){}
 public record Session(String token,String email,String role){}
 @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
 public Session register(@Valid @RequestBody Credentials c){
  String email=c.email().strip().toLowerCase(Locale.ROOT);
  if(accounts.findByEmail(email).isPresent())throw new ResponseStatusException(HttpStatus.CONFLICT,"Email already registered");
  if(c.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new IllegalArgumentException("Password exceeds 72 UTF-8 bytes");
  Account a=new Account();a.id=UUID.randomUUID();a.email=email;a.passwordHash=passwords.encode(c.password());a.role="USER";accounts.saveAndFlush(a);return session(a);
 }
 @PostMapping("/login") public Session login(@Valid @RequestBody Credentials c){
  if(c.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
  Account a=accounts.findByEmail(c.email().strip().toLowerCase(Locale.ROOT)).orElse(null);
  if(a==null || !passwords.matches(c.password(),a.passwordHash))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
  return session(a);
 }
 private Session session(Account a){
  Instant now=Instant.now();JwtClaimsSet claims=JwtClaimsSet.builder().subject(a.id.toString()).issuedAt(now).expiresAt(now.plusSeconds(3600)).claim("role",List.of(a.role)).claim("email",a.email).build();
  String token=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
  return new Session(token,a.email,a.role);
 }
}