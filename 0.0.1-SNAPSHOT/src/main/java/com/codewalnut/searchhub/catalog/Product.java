package com.codewalnut.searchhub.catalog;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "products")
public record Product(
		@Id String id,
		String name,
		String nameKey,
		ProductCategory category,
		int priceCents,
		boolean active) {
	public Product(String id, String name, ProductCategory category, int priceCents, boolean active) {
		this(id, name, name.toLowerCase(java.util.Locale.ROOT), category, priceCents, active);
	}
}
