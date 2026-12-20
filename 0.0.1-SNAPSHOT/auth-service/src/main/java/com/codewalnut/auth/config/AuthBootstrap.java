package com.codewalnut.auth.config;

import com.codewalnut.auth.user.UserAccount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AuthBootstrap implements CommandLineRunner {
	private final MongoTemplate authMongo;
	private final PasswordEncoder passwordEncoder;
	private final boolean seedEnabled;

	public AuthBootstrap(
			MongoTemplate authMongo,
			PasswordEncoder passwordEncoder,
			@Value("${searchhub.seed.enabled:true}") boolean seedEnabled) {
		this.authMongo = authMongo;
		this.passwordEncoder = passwordEncoder;
		this.seedEnabled = seedEnabled;
	}

	@Override
	public void run(String... args) {
		if (!seedEnabled) {
			return;
		}
		seedUser("viewer", "ViewerDemo123!", "VIEWER");
		seedUser("admin", "AdminDemo123!", "ADMIN");
	}

	private void seedUser(String username, String password, String role) {
		if (authMongo.findById(username, UserAccount.class) == null) {
			authMongo.insert(new UserAccount(username, passwordEncoder.encode(password), role));
		}
	}
}
