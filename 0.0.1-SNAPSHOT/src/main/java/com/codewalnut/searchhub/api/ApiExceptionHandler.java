package com.codewalnut.searchhub.api;

import com.codewalnut.searchhub.catalog.ProductService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
	@ExceptionHandler(ProductService.ProductNotFoundException.class)
	ResponseEntity<Map<String, String>> productNotFound() {
		return error(HttpStatus.NOT_FOUND, "Product not found");
	}

	@ExceptionHandler({
			IllegalArgumentException.class,
			MethodArgumentNotValidException.class,
			MethodArgumentTypeMismatchException.class
	})
	ResponseEntity<Map<String, String>> badRequest(Exception exception) {
		String message = exception instanceof IllegalArgumentException && exception.getMessage() != null
				? exception.getMessage()
				: "Invalid request";
		return error(HttpStatus.BAD_REQUEST, message);
	}

	private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(Map.of("message", message));
	}
}
