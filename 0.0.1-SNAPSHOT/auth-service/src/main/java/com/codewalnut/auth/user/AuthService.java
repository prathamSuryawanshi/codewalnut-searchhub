package com.codewalnut.auth.user;

import com.codewalnut.auth.security.JwtService;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
	private final MongoTemplate authMongo;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	public AuthService(
			MongoTemplate authMongo,
			PasswordEncoder passwordEncoder,
			JwtService jwtService) {
		this.authMongo = authMongo;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
	}

	public LoginResponse login(String username, String password) {
		UserAccount user = authMongo.findById(username, UserAccount.class);
		if (user == null || !passwordEncoder.matches(password, user.passwordHash())) {
			throw new InvalidCredentialsException();
		}
		return new LoginResponse(jwtService.issue(user.username(), user.role()), user.role());
	}

	public record LoginResponse(String accessToken, String role) {
	}

	public static class InvalidCredentialsException extends RuntimeException {
	}
}
