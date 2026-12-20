package com.codewalnut.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.codewalnut.auth.config.JwtProperties;
import com.codewalnut.auth.security.JwtService;
import com.codewalnut.auth.user.AuthService;
import com.codewalnut.auth.user.UserAccount;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTests {
	@Test
	void bcryptLoginReturnsTokenWithStoredRoleAndNoCredentialFields() {
		MongoTemplate mongo = mock(MongoTemplate.class);
		PasswordEncoder encoder = new BCryptPasswordEncoder();
		JwtService jwtService = new JwtService(
				new JwtProperties("local-searchhub-demo-signing-key-change-me"));
		when(mongo.findById(eq("viewer"), eq(UserAccount.class)))
				.thenReturn(new UserAccount("viewer", encoder.encode("ViewerDemo123!"), "VIEWER"));
		AuthService auth = new AuthService(mongo, encoder, jwtService);

		AuthService.LoginResponse response = auth.login("viewer", "ViewerDemo123!");
		Claims claims = Jwts.parser()
				.verifyWith(Keys.hmacShaKeyFor(
						"local-searchhub-demo-signing-key-change-me".getBytes(StandardCharsets.UTF_8)))
				.requireIssuer("codewalnut-catalog")
				.build()
				.parseSignedClaims(response.accessToken())
				.getPayload();

		assertThat(response.role()).isEqualTo("VIEWER");
		assertThat(claims.getSubject()).isEqualTo("viewer");
		assertThat(claims.get("roles", List.class)).containsExactly("VIEWER");
		assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
		assertThat(response.toString()).doesNotContain("ViewerDemo123!", "passwordHash");
	}

	@Test
	void unknownAccountAndWrongPasswordShareGenericFailure() {
		MongoTemplate mongo = mock(MongoTemplate.class);
		PasswordEncoder encoder = new BCryptPasswordEncoder();
		when(mongo.findById(eq("missing"), eq(UserAccount.class))).thenReturn(null);
		when(mongo.findById(eq("viewer"), eq(UserAccount.class)))
				.thenReturn(new UserAccount("viewer", encoder.encode("ViewerDemo123!"), "VIEWER"));
		AuthService auth = new AuthService(
				mongo, encoder,
				new JwtService(new JwtProperties("local-searchhub-demo-signing-key-change-me")));

		assertThatThrownBy(() -> auth.login("missing", "wrong"))
				.isInstanceOf(AuthService.InvalidCredentialsException.class);
		assertThatThrownBy(() -> auth.login("viewer", "wrong"))
				.isInstanceOf(AuthService.InvalidCredentialsException.class);
	}

}
