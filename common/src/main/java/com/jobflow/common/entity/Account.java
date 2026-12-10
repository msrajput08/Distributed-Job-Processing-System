package com.jobflow.common.entity;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="accounts")
public class Account {
 @Id public UUID id;
 @Column(nullable=false,unique=true) public String email;
 @Column(nullable=false) public String passwordHash;
 @Column(nullable=false) public String role;
}