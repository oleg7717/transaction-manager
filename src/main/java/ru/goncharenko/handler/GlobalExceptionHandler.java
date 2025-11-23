package ru.goncharenko.handler;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import ru.goncharenko.dto.SqlExecutionResult;

import java.sql.SQLException;

@ControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(Exception.class)
	public ResponseEntity<SqlExecutionResult> handleException(Exception e) {
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(SqlExecutionResult.error("Internal server error: " + e.getMessage()));
	}

	@ExceptionHandler(SQLException.class)
	public ResponseEntity<SqlExecutionResult> handleSqlException(SQLException e) {
		return ResponseEntity.badRequest()
				.body(SqlExecutionResult.error("SQL error: " + e.getMessage()));
	}
}
