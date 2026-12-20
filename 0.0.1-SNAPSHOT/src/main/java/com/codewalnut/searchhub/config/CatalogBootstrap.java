package com.codewalnut.searchhub.config;

import com.codewalnut.searchhub.catalog.Product;
import com.codewalnut.searchhub.catalog.ProductCategory;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

@Component
public class CatalogBootstrap implements CommandLineRunner {
	private final MongoTemplate catalogMongo;
	private final boolean seedEnabled;

	public CatalogBootstrap(
			@Qualifier("catalogMongoTemplate") MongoTemplate catalogMongo,
			@Value("${searchhub.seed.enabled:true}") boolean seedEnabled) {
		this.catalogMongo = catalogMongo;
		this.seedEnabled = seedEnabled;
	}

	@Override
	public void run(String... args) {
		catalogMongo.indexOps(Product.class).createIndex(
				new Index().on("active", Sort.Direction.ASC)
						.on("nameKey", Sort.Direction.ASC)
						.on("_id", Sort.Direction.ASC)
						.named("active_nameKey_id"));
		catalogMongo.indexOps(Product.class).createIndex(
				new Index().on("active", Sort.Direction.ASC)
						.on("category", Sort.Direction.ASC)
						.on("nameKey", Sort.Direction.ASC)
						.on("_id", Sort.Direction.ASC)
						.named("active_category_nameKey_id"));
		if (!seedEnabled) {
			return;
		}
		if (catalogMongo.getCollection("products").countDocuments() == 0) {
			seedProducts();
		}
	}

	private void seedProducts() {
		List<Product> products = new ArrayList<>(50_007);
		products.add(new Product("FIX-001", "Alpha Drill", ProductCategory.TOOLS, 10_000, true));
		products.add(new Product("FIX-002", "Alpha Drill", ProductCategory.TOOLS, 12_000, true));
		products.add(new Product("FIX-003", "Alpha Driver", ProductCategory.TOOLS, 8_500, true));
		products.add(new Product("FIX-004", "Alpha Hidden", ProductCategory.TOOLS, 4_000, false));
		products.add(new Product("FIX-005", "A+B Adapter", ProductCategory.ELECTRONICS, 2_500, true));
		products.add(new Product("FIX-006", "AB Adapter", ProductCategory.ELECTRONICS, 2_600, true));
		products.add(new Product("FIX-007", "Alpha Notebook", ProductCategory.OFFICE, 1_200, true));
		ProductCategory[] categories = ProductCategory.values();
		for (int i = 1; i <= 50_000; i++) {
			String name = "Item %05d".formatted(i);
			products.add(new Product(
					"ITEM-%05d".formatted(i),
					name,
					categories[(i - 1) % categories.length],
					500 + (i * 37 % 50_000),
					i % 19 != 0));
		}
		catalogMongo.insertAll(products);
	}
}
