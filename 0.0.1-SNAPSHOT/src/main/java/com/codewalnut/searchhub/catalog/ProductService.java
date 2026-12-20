package com.codewalnut.searchhub.catalog;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
public class ProductService {
	private final MongoTemplate catalogMongo;

	public ProductService(@Qualifier("catalogMongoTemplate") MongoTemplate catalogMongo) {
		this.catalogMongo = catalogMongo;
	}

	public void setVisibility(String id, boolean active) {
		var result = catalogMongo.updateFirst(
				Query.query(Criteria.where("_id").is(id)),
				Update.update("active", active),
				Product.class);
		if (result.getMatchedCount() == 0) {
			throw new ProductNotFoundException();
		}
	}

	public static class ProductNotFoundException extends RuntimeException {
	}
}
