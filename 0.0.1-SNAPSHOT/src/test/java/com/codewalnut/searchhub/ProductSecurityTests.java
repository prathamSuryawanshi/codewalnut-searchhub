package com.codewalnut.searchhub;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codewalnut.searchhub.catalog.ProductCategory;
import com.codewalnut.searchhub.catalog.ProductDtos;
import com.codewalnut.searchhub.catalog.ProductSearchService;
import com.codewalnut.searchhub.catalog.ProductService;
import com.codewalnut.searchhub.config.JwtProperties;
import com.codewalnut.searchhub.config.SecurityConfiguration;
import com.codewalnut.searchhub.security.JwtAuthenticationFilter;
import com.codewalnut.searchhub.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(controllers = com.codewalnut.searchhub.catalog.ProductController.class)
@Import({SecurityConfiguration.class, JwtAuthenticationFilter.class, ProductSecurityTests.JwtTestConfiguration.class})
class ProductSecurityTests {
	private static final String SECRET = "local-searchhub-demo-signing-key-change-me";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private ObjectMapper objectMapper;

	@MockitoBean
	private ProductSearchService searchService;

	@MockitoBean
	private ProductService productService;

	@Test
	void searchRequiresValidSignedTokenAndAcceptsViewerRole() throws Exception {
		mockMvc.perform(get("/api/products/search"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/products/search")
						.header("Authorization", "Bearer not-a-jwt"))
				.andExpect(status().isUnauthorized());

		when(searchService.search(any(), any(), any(), any())).thenReturn(
				new ProductDtos.SearchResponse(
						List.of(new ProductDtos.Item("FIX-001", "Alpha Drill", ProductCategory.TOOLS, 10_000)),
						0, 20, 1, 1));
		mockMvc.perform(get("/api/products/search")
						.header("Authorization", "Bearer " + jwtService.issue("viewer", "VIEWER")))
				.andExpect(status().isOk());
	}

	@Test
	void visibilityRequiresAdminAndReturnsNotFoundForUnknownProduct() throws Exception {
		String body = objectMapper.writeValueAsString(java.util.Map.of("active", false));
		mockMvc.perform(patch("/api/products/FIX-001/visibility")
						.header("Authorization", "Bearer " + jwtService.issue("viewer", "VIEWER"))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isForbidden());
		verify(productService, never()).setVisibility(any(), anyBoolean());

		mockMvc.perform(patch("/api/products/FIX-001/visibility")
						.header("Authorization", "Bearer " + jwtService.issue("admin", "ADMIN"))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isNoContent());
		verify(productService).setVisibility("FIX-001", false);

		mockMvc.perform(patch("/api/products/FIX-001/visibility")
						.header("Authorization", "Bearer " + jwtService.issue("admin", "ADMIN"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"active\":\"false\"}"))
				.andExpect(status().isBadRequest());

		doThrow(new ProductService.ProductNotFoundException())
				.when(productService).setVisibility("missing", false);
		mockMvc.perform(patch("/api/products/missing/visibility")
						.header("Authorization", "Bearer " + jwtService.issue("admin", "ADMIN"))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isNotFound());
		verify(productService).setVisibility(eq("missing"), eq(false));
	}

	@Test
	void expiredTokenIsUnauthorized() throws Exception {
		String expired = Jwts.builder()
				.subject("viewer")
				.issuer("codewalnut-catalog")
				.expiration(new Date(System.currentTimeMillis() - 1_000))
				.signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
				.compact();
		mockMvc.perform(get("/api/products/search")
						.header("Authorization", "Bearer " + expired))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void validTokenWithoutRequiredRoleIsForbidden() throws Exception {
		String tokenWithoutRoles = Jwts.builder()
				.subject("viewer")
				.issuer("codewalnut-catalog")
				.expiration(new Date(System.currentTimeMillis() + 60_000))
				.signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
				.compact();
		mockMvc.perform(get("/api/products/search")
						.header("Authorization", "Bearer " + tokenWithoutRoles))
				.andExpect(status().isForbidden());
	}

	@TestConfiguration
	static class JwtTestConfiguration {
		@Bean
		JwtService jwtService() {
			return new JwtService(new JwtProperties(SECRET));
		}
	}
}
