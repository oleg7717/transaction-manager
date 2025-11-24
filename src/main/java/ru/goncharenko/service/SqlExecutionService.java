package ru.goncharenko.service;

import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import org.hibernate.HibernateError;
import org.hibernate.HibernateException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.springframework.stereotype.Component;
import ru.goncharenko.dto.SqlExecutionResult;
import ru.goncharenko.dto.TransactionStatus;
import ru.goncharenko.txn.SessionService;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class SqlExecutionService {
	private final SessionService sessionService;
	private final SessionFactory sessionFactory;
	private static final Set<String> TRANSACTIONAL_KEYWORDS = Set.of("INSERT", "UPDATE", "DELETE");

	SqlExecutionService(SessionService sessionService, SessionFactory sessionFactory) {
		this.sessionService = sessionService;
		this.sessionFactory = sessionFactory;
	}

	public SqlExecutionResult executeQuery(String sql, String userId) {
		try {
			if (isTransactionalQuery(sql) || hasNonCommitedTransaction(userId)) {
				return executeTransactionalQuery(sql, userId);
			} else {
				return executeNonTransactionalQuery(sql, userId);
			}
		} catch (SQLException sqlException) {
			return SqlExecutionResult.error("Execution failed: " + sqlException.getMessage());
		}
	}

	private boolean isTransactionalQuery(String sql) {
		return TRANSACTIONAL_KEYWORDS.stream().anyMatch(sql.trim().toUpperCase()::startsWith);
	}

	private boolean hasNonCommitedTransaction(String userId) {
		return sessionService.hasActiveTransaction(userId);
	}

	private SqlExecutionResult executeTransactionalQuery(String sql, String userId) throws SQLException {
		Session session = sessionService.getSessionForUser(userId);

		if (!sessionService.hasActiveTransaction(userId)) {
			sessionService.beginTransaction(userId);
		}

		return executeNativeQuery(session, sql, userId);
	}

	private SqlExecutionResult executeNonTransactionalQuery(String sql, String userId) {
		if (sql.trim().toUpperCase().startsWith("SELECT")) {
			Session session = sessionService.getSessionForUser(userId);
			return executeNativeQuery(session, sql, userId);
		} else {
			try (Session tempSession = sessionFactory.openSession()) {
				Transaction transaction = tempSession.beginTransaction();
				try {
					int result = tempSession.createNativeMutationQuery(sql).executeUpdate();
					transaction.commit();
					return SqlExecutionResult.success(
							List.of(Map.of("affected_rows", result)),
							"Non-transactional DML executed successfully"
					);
				} catch (HibernateException he) {
					transaction.rollback();
					return SqlExecutionResult.error("Execution failed: " + he.getMessage());
				}
			}
		}
	}

	private SqlExecutionResult executeNativeQuery(Session session, String sql, String userId) {
		if (isTransactionalQuery(sql)) {
			int affectedRows = session.createNativeMutationQuery(sql).executeUpdate();
			return SqlExecutionResult.success(
					List.of(Map.of("affected_rows", affectedRows)),
					"DML executed successfully (transaction open for user: " + userId + ")"
			);
		} else {
			List<Tuple> tuples = session.createNativeQuery(sql, Tuple.class).getResultList();
			List<Map<String, Object>> result = convertResultToJson(tuples);
			return SqlExecutionResult.success(result, "Query executed successfully");
		}
	}

	private List<Map<String, Object>> convertResultToJson(List<Tuple> tuples) {
		List<Map<String, Object>> results = new ArrayList<>();
		for (Tuple tuple : tuples) {
			Map<String, Object> row = new LinkedHashMap<>();
			for (TupleElement<?> element : tuple.getElements()) {
				String columnName = element.getAlias();
				Object value = tuple.get(element);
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
			sessionService.commitTransaction(userId);
			message = "Transaction commited successfully";
		}

		return SqlExecutionResult.success(message);
	}

	public SqlExecutionResult rollbackUserTransaction(String userId) throws SQLException {
		String message;
		if (!hasNonCommitedTransaction(userId)) {
			message = "No active transaction for user: " + userId;
		} else {
			sessionService.rollbackTransaction(userId);
			message = "Transaction rolled back successfully";
		}

		return SqlExecutionResult.success(message);
	}

	public TransactionStatus getUserTransactionStatus(String userId) {
		Session session = sessionService.getSessionForUser(userId);
		boolean sessionOpen = session != null && session.isOpen();
		boolean hasTransaction = sessionService.hasActiveTransaction(userId);
		return new TransactionStatus(userId, sessionOpen, hasTransaction);
	}

	public void closeUserSession(String userId) {
		sessionService.closeUserSession(userId);
	}
}
