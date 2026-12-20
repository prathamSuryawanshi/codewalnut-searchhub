package com.codewalnut.searchhub.config;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;

@Configuration
public class MongoConfiguration {
	@Bean
	MongoClient searchHubMongoClient(@Value("${spring.data.mongodb.uri}") String uri) {
		return MongoClients.create(uri);
	}

	@Bean
	@Qualifier("catalogMongoTemplate")
	MongoTemplate catalogMongoTemplate(
			MongoClient client,
			@Value("${searchhub.mongodb.catalog-database}") String database) {
		return new MongoTemplate(new SimpleMongoClientDatabaseFactory(client, database));
	}

}
