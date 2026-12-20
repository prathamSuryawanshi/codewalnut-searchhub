package com.codewalnut.auth.user;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "users")
public record UserAccount(@Id String username, String passwordHash, String role) {
}
