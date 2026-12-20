package com.codewalnut.searchhub.security;

import com.codewalnut.searchhub.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
	private static final String ISSUER = "codewalnut-catalog";
	private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(30);
	private final SecretKey signingKey;

	public JwtService(JwtProperties properties) {
		byte[] keyBytes = properties.secret().getBytes(StandardCharsets.UTF_8);
		if (keyBytes.length < 32) {
			throw new IllegalArgumentException("JWT signing secret must be at least 32 bytes");
		}
		this.signingKey = Keys.hmacShaKeyFor(keyBytes);
	}

	public String issue(String username, String role) {
		Instant now = Instant.now();
		return Jwts.builder()
				.subject(username)
				.issuer(ISSUER)
				.issuedAt(Date.from(now))
				.expiration(Date.from(now.plus(TOKEN_LIFETIME)))
				.claim("roles", List.of(role))
				.signWith(signingKey)
				.compact();
	}

	public Claims parse(String token) {
		return Jwts.parser()
				.verifyWith(signingKey)
				.requireIssuer(ISSUER)
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}
}
