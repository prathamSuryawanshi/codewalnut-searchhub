package com.codewalnut.searchhub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.codewalnut.searchhub.catalog.Product;
import com.codewalnut.searchhub.catalog.ProductCategory;
import com.codewalnut.searchhub.catalog.ProductDtos;
import com.codewalnut.searchhub.catalog.ProductSearchService;
import com.codewalnut.searchhub.config.JwtProperties;
import com.codewalnut.searchhub.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

class ApplicationTests {
	@Test
	void searchTrimsAndNormalizesPrefixAndReturnsExactPagedMetadata() {
		MongoTemplate mongo = mock(MongoTemplate.class);
		ProductSearchService search = new ProductSearchService(mongo);
		when(mongo.count(any(Query.class), eq(Product.class))).thenReturn(3L);
		when(mongo.find(any(Query.class), eq(Product.class))).thenReturn(List.of(
				new Product("FIX-001", "Alpha Drill", ProductCategory.TOOLS, 10_000, true),
				new Product("FIX-002", "Alpha Drill", ProductCategory.TOOLS, 12_000, true)));

		ProductDtos.SearchResponse result = search.search(" ALPHA ", "TOOLS", 0, 2);

		assertThat(result.items()).extracting(ProductDtos.Item::id)
				.containsExactly("FIX-001", "FIX-002");
		assertThat(result.total()).isEqualTo(3);
		assertThat(result.totalPages()).isEqualTo(2);
		assertThat(result.page()).isZero();
		assertThat(result.size()).isEqualTo(2);
		org.mockito.ArgumentCaptor<Query> captured = org.mockito.ArgumentCaptor.forClass(Query.class);
		verify(mongo).find(captured.capture(), eq(Product.class));
		assertThat(captured.getValue().getSkip()).isZero();
		assertThat(captured.getValue().getLimit()).isEqualTo(2);
		assertThat(captured.getValue().getSortObject().get("nameKey")).isEqualTo(1);
		assertThat(captured.getValue().getSortObject().get("_id")).isEqualTo(1);
	}

	@Test
	void searchTreatsRegexCharactersAsLiteralAndRejectsBadBoundsBeforeDatabaseAccess() {
		MongoTemplate mongo = mock(MongoTemplate.class);
		ProductSearchService search = new ProductSearchService(mongo);
		when(mongo.count(any(Query.class), eq(Product.class))).thenReturn(0L);
		when(mongo.find(any(Query.class), eq(Product.class))).thenReturn(List.of());

		assertThat(search.search(" .* ", null, 0, 20).total()).isZero();
		org.mockito.ArgumentCaptor<Query> captured = org.mockito.ArgumentCaptor.forClass(Query.class);
		verify(mongo).count(captured.capture(), eq(Product.class));
		Pattern literalPrefix = (Pattern) captured.getValue().getQueryObject().get("nameKey");
		assertThat(literalPrefix.pattern()).isEqualTo("^\\.\\*");
		assertThatThrownBy(() -> search.search("", "TO", 0, 20))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> search.search("", null, 1001, 20))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> search.search("", null, -1, 20))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> search.search("", null, 0, 0))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> search.search("", null, 0, 101))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> search.search("x".repeat(81), null, 0, 20))
				.isInstanceOf(IllegalArgumentException.class);
		verify(mongo, times(1)).find(any(Query.class), eq(Product.class));
		verify(mongo, times(1)).count(any(Query.class), eq(Product.class));
	}

	@Test
	void jwtParsingRejectsInvalidSignatureAndExpiredTokens() {
		String secret = "local-searchhub-demo-signing-key-change-me";
		JwtService jwtService = new JwtService(new JwtProperties(secret));
		SecretKey differentKey = Keys.hmacShaKeyFor(
				"another-signing-key-that-is-at-least-32-bytes".getBytes(StandardCharsets.UTF_8));
		String invalidSignature = Jwts.builder()
				.subject("viewer")
				.issuer("codewalnut-catalog")
				.expiration(new Date(System.currentTimeMillis() + 60_000))
				.signWith(differentKey)
				.compact();
		SecretKey expectedKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
		String expired = Jwts.builder()
				.subject("viewer")
				.issuer("codewalnut-catalog")
				.expiration(new Date(System.currentTimeMillis() - 1_000))
				.signWith(expectedKey)
				.compact();

		assertThatThrownBy(() -> jwtService.parse(invalidSignature)).isInstanceOf(JwtException.class);
		assertThatThrownBy(() -> jwtService.parse(expired)).isInstanceOf(JwtException.class);
	}
}
