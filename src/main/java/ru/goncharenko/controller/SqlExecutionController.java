package ru.goncharenko.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.goncharenko.dto.SqlExecutionRequest;
import ru.goncharenko.dto.SqlExecutionResult;
import ru.goncharenko.dto.TransactionStatus;
import ru.goncharenko.service.SqlExecutionService;

import java.util.Map;

@RestController
@RequestMapping("/api/sql")
public class SqlExecutionController {

	private final SqlExecutionService sqlExecutionService;

	public SqlExecutionController(SqlExecutionService sqlExecutionService) {
		this.sqlExecutionService = sqlExecutionService;
	}

	@PostMapping("/execute")
	public ResponseEntity<SqlExecutionResult> executeSql(@RequestBody SqlExecutionRequest request) {
		if (request.getSql() == null || request.getSql().trim().isEmpty()) {
			return ResponseEntity.badRequest()
					.body(SqlExecutionResult.error("SQL query cannot be empty"));
		}

		if (request.getUserId() == null || request.getUserId().trim().isEmpty()) {
			return ResponseEntity.badRequest()
					.body(SqlExecutionResult.error("User ID is required"));
		}

		SqlExecutionResult result = sqlExecutionService.executeQuery(request.getSql(), request.getUserId());

		return result.isSuccess() ?
				ResponseEntity.ok(result) :
				ResponseEntity.badRequest().body(result);
	}

	@PostMapping("/{userId}/commit")
	public ResponseEntity<SqlExecutionResult> commitTransaction(@PathVariable String userId) {
		try {
			SqlExecutionResult result = sqlExecutionService.commitUserTransaction(userId);
			return result.isSuccess() ?
					ResponseEntity.ok(result) :
					ResponseEntity.badRequest().body(result);
		} catch (Exception e) {
			return ResponseEntity.badRequest().body(SqlExecutionResult.error("Commit failed: " + e.getMessage()));
		}
	}

	@PostMapping("/{userId}/rollback")
	public ResponseEntity<SqlExecutionResult> rollbackTransaction(@PathVariable String userId) {
		try {
			SqlExecutionResult result = sqlExecutionService.rollbackUserTransaction(userId);
			return result.isSuccess() ?
					ResponseEntity.ok(result) :
					ResponseEntity.badRequest().body(result);
		} catch (Exception e) {
			return ResponseEntity.badRequest().body(SqlExecutionResult.error("Rollback failed: " + e.getMessage()));
		}
	}

	@GetMapping("/{userId}/status")
	public ResponseEntity<TransactionStatus> getTransactionStatus(@PathVariable String userId) {
		TransactionStatus status = sqlExecutionService.getUserTransactionStatus(userId);
		return ResponseEntity.ok(status);
	}
}
