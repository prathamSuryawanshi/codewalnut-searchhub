package com.codewalnut.searchhub.catalog;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchService {
	private final MongoTemplate catalogMongo;

	public ProductSearchService(@Qualifier("catalogMongoTemplate") MongoTemplate catalogMongo) {
		this.catalogMongo = catalogMongo;
	}

	public ProductDtos.SearchResponse search(
			String queryText, String categoryText, Integer pageInput, Integer sizeInput) {
		String normalized = normalizeQuery(queryText);
		if (normalized.length() > 80) {
			throw new IllegalArgumentException("q must be at most 80 characters");
		}
		int page = pageInput == null ? 0 : pageInput;
		int size = sizeInput == null ? 20 : sizeInput;
		if (page < 0 || page > 1000) {
			throw new IllegalArgumentException("page must be between 0 and 1000");
		}
		if (size < 1 || size > 100) {
			throw new IllegalArgumentException("size must be between 1 and 100");
		}

		ProductCategory category = parseCategory(categoryText);
		Criteria criteria = Criteria.where("active").is(true);
		if (!normalized.isEmpty()) {
			criteria.and("nameKey").regex(literalPrefix(normalized));
		}
		if (category != null) {
			criteria.and("category").is(category);
		}
		Query filter = Query.query(criteria);
		long total = catalogMongo.count(filter, Product.class);

		Query pageQuery = Query.query(criteria)
				.with(Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("_id")))
				.skip((long) page * size)
				.limit(size);
		pageQuery.fields().include("_id").include("name").include("category").include("priceCents");
		List<ProductDtos.Item> items = catalogMongo.find(pageQuery, Product.class).stream()
				.map(ProductDtos.Item::from)
				.toList();
		int totalPages = total == 0 ? 0 : (int) ((total + size - 1) / size);
		return new ProductDtos.SearchResponse(items, page, size, total, totalPages);
	}

	static String normalizeQuery(String queryText) {
		return queryText == null ? "" : queryText.trim().toLowerCase(Locale.ROOT);
	}

	private static Pattern literalPrefix(String value) {
		StringBuilder regex = new StringBuilder("^");
		for (char character : value.toCharArray()) {
			if ("\\.^$|?*+()[]{}".indexOf(character) >= 0) {
				regex.append('\\');
			}
			regex.append(character);
		}
		return Pattern.compile(regex.toString());
	}

	private static ProductCategory parseCategory(String categoryText) {
		if (categoryText == null || categoryText.trim().isEmpty()) {
			return null;
		}
		try {
			return ProductCategory.valueOf(categoryText.trim());
		} catch (IllegalArgumentException exception) {
			throw new IllegalArgumentException("category must be TOOLS, OFFICE, or ELECTRONICS");
		}
	}
}
