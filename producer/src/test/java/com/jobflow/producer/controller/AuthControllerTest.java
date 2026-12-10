package com.jobflow.producer.controller;
import com.jobflow.common.repository.AccountRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.spec.SecretKeySpec;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class AuthControllerTest {
 AccountRepository accounts=mock(AccountRepository.class);BCryptPasswordEncoder bcrypt=new BCryptPasswordEncoder();
 SecretKeySpec key=new SecretKeySpec(new byte[32],"HmacSHA256");
 AuthController auth=new AuthController(accounts,bcrypt,new NimbusJwtEncoder(new ImmutableSecret<>(key)));
 @Test void registrationHashesAndSigns(){var credentials=new AuthController.Credentials("Test@example.com","password123");var session=auth.register(credentials);assertEquals("USER",session.role());assertEquals("test@example.com",session.email());var jwt=NimbusJwtDecoder.withSecretKey(key).build().decode(session.token());assertEquals(List.of("USER"),jwt.getClaimAsStringList("role"));verify(accounts).saveAndFlush(argThat(a->bcrypt.matches(credentials.password(),a.passwordHash)&&!a.passwordHash.equals(credentials.password())));}
 @Test void invalidLogin(){assertThrows(ResponseStatusException.class,()->auth.login(new AuthController.Credentials("missing@example.com","password123")));}
}