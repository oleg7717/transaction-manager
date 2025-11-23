package ru.goncharenko.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ru.goncharenko.dto.SqlExecutionResult;
import ru.goncharenko.dto.TransactionStatus;
import ru.goncharenko.txn.TransactionService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class SqlExecutionService {

	private final TransactionService transactionService;
	private final JdbcTemplate jdbcTemplate;
//	private static final Set<String> DML_KEYWORDS = Set.of("INSERT", "UPDATE", "DELETE", "MERGE");
//	private static final Set<String> DDL_KEYWORDS = Set.of("CREATE", "ALTER", "DROP", "TRUNCATE");
	private static final Set<String> TRANSACTIONAL_KEYWORDS = Set.of("INSERT", "UPDATE", "DELETE");

	SqlExecutionService(TransactionService transactionService, JdbcTemplate jdbcTemplate) {
		this.transactionService = transactionService;
		this.jdbcTemplate = jdbcTemplate;
	}

	public SqlExecutionResult executeQuery(String sql, String userId) {
		String normalizedSql = sql.trim().toUpperCase();

		try {
			if (isTransactionalQuery(normalizedSql) || hasNonCommitedTransaction(userId)) {
				return executeTransactionalQuery(sql, userId);
			} else {
				return executeNonTransactionalQuery(sql);
			}
		} catch (SQLException sqlException) {
			return SqlExecutionResult.error("Execution failed: " + sqlException.getMessage());
		}
	}

	private boolean isTransactionalQuery(String sql) {
		return TRANSACTIONAL_KEYWORDS.stream().anyMatch(sql::startsWith);
	}

	private boolean hasNonCommitedTransaction(String userId) {
		return transactionService.hasActiveTransaction(userId);
	}

	private SqlExecutionResult executeTransactionalQuery(String sql, String userId) throws SQLException {
		Connection userConnection = transactionService.getConnectionForUser(userId);

		try (PreparedStatement stmt = userConnection.prepareStatement(sql)) {
			boolean isResultSet = stmt.execute();

			if (isResultSet) {
				try (ResultSet rs = stmt.getResultSet()) {
					List<Map<String, Object>> results = convertResultSetToJson(rs);
					return SqlExecutionResult.success(results, "Query executed successfully (transaction open)");
				}
			} else {
				int updateCount = stmt.getUpdateCount();
				return SqlExecutionResult.success(
						List.of(Map.of("affected_rows", updateCount)),
						"DML executed successfully (transaction open)"
				);
			}
		}
	}

	private SqlExecutionResult executeNonTransactionalQuery(String sql) {
		if (sql.trim().toUpperCase().startsWith("SELECT")) {
			List<Map<String, Object>> results = jdbcTemplate.queryForList(sql);
			return SqlExecutionResult.success(results, "Query executed successfully");
		} else {
			int affectedRows = jdbcTemplate.update(sql);
			return SqlExecutionResult.success(
					List.of(Map.of("affected_rows", affectedRows)),
					"Non-transactional DML executed successfully"
			);
		}
	}

	private List<Map<String, Object>> convertResultSetToJson(ResultSet rs) throws SQLException {
		List<Map<String, Object>> results = new ArrayList<>();
		ResultSetMetaData metaData = rs.getMetaData();
		int columnCount = metaData.getColumnCount();

		while (rs.next()) {
			Map<String, Object> row = new LinkedHashMap<>();
			for (int i = 1; i <= columnCount; i++) {
				String columnName = metaData.getColumnLabel(i);
				Object value = rs.getObject(i);
				row.put(columnName, value);
			}
			results.add(row);
		}
		return results;
	}

	public SqlExecutionResult commitUserTransaction(String userId) throws SQLException {
		String message;
		if (!hasNonCommitedTransaction(userId)) {
			message = "No active transaction for user: " + userId;
		} else {
			transactionService.commitTransaction(userId);
			message = "Transaction commited successfully";
		}

		return SqlExecutionResult.success(message);
	}

	public SqlExecutionResult rollbackUserTransaction(String userId) throws SQLException {
		String message;
		if (!hasNonCommitedTransaction(userId)) {
			message = "No active transaction for user: " + userId;
		} else {
			transactionService.rollbackTransaction(userId);
			message = "Transaction rolled back successfully";
		}

		return SqlExecutionResult.success(message);
	}

	public TransactionStatus getUserTransactionStatus(String userId) {
		boolean hasTransaction = transactionService.hasActiveTransaction(userId);
		return new TransactionStatus(userId, hasTransaction);
	}
}
