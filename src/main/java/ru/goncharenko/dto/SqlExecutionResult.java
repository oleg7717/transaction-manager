package ru.goncharenko.dto;

import lombok.Getter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Getter
public class SqlExecutionResult {
	private boolean success;
	private String message;
	private List<Map<String, Object>> data;
	private String timestamp;

	public SqlExecutionResult(boolean success, String message, List<Map<String, Object>> data) {
		this.success = success;
		this.message = message;
		this.data = data != null ? data : new ArrayList<>();
		this.timestamp = Instant.now().toString();
	}

	public static SqlExecutionResult success(List<Map<String, Object>> data, String message) {
		return new SqlExecutionResult(true, message, data);
	}

	public static SqlExecutionResult success(String message) {
		return new SqlExecutionResult(true, message, null);
	}

	public static SqlExecutionResult error(String message) {
		return new SqlExecutionResult(false, message, null);
	}
}
