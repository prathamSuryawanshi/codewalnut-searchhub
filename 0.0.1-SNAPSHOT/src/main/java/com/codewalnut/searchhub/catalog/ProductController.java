package com.codewalnut.searchhub.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {
	private final ProductSearchService searchService;
	private final ProductService productService;

	public ProductController(ProductSearchService searchService, ProductService productService) {
		this.searchService = searchService;
		this.productService = productService;
	}

	@GetMapping("/search")
	@PreAuthorize("hasAnyRole('VIEWER', 'ADMIN')")
	public ProductDtos.SearchResponse search(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size) {
		return searchService.search(q, category, page, size);
	}

	@PatchMapping("/{id}/visibility")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Void> setVisibility(
			@PathVariable String id,
			@Valid @RequestBody VisibilityRequest request) {
		if (request == null || request.active() == null || !request.active().isBoolean()) {
			throw new IllegalArgumentException("active must be a boolean");
		}
		productService.setVisibility(id, request.active().booleanValue());
		return ResponseEntity.noContent().build();
	}

	public record VisibilityRequest(@NotNull JsonNode active) {
	}
}
