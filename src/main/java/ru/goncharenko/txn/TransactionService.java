package ru.goncharenko.txn;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TransactionService {
	private static final Logger log = LoggerFactory.getLogger(TransactionService.class);
	private final DataSource dataSource;
	private final Map<String, Connection> userConnections = new ConcurrentHashMap<>();
	private final Map<String, Boolean> userTransactionStatus = new ConcurrentHashMap<>();

	TransactionService(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	public Connection getConnectionForUser(String userId) {
		return userConnections.computeIfAbsent(userId, key -> {
			try {
				Connection connection = dataSource.getConnection();
				connection.setAutoCommit(false);
				userTransactionStatus.put(userId, true);
				return connection;
			} catch (SQLException e) {
				throw new RuntimeException("Failed to create connection for user: " + userId, e);
			}
		});
	}

	public void commitTransaction(String userId) throws SQLException {
		Connection connection = userConnections.get(userId);
		if (connection != null && !connection.isClosed() && hasActiveTransaction(userId)) {
			connection.commit();
			connection.close();
			userConnections.remove(userId);
			userTransactionStatus.remove(userId);
		}
	}

	public void rollbackTransaction(String userId) throws SQLException {
		Connection connection = userConnections.get(userId);

		if (connection != null && !connection.isClosed()) {
			connection.rollback();
			connection.close();
			userConnections.remove(userId);
			userTransactionStatus.remove(userId);
		}
	}

	public void cleanupUserConnection(String userId) {
		try {
			Connection connection = userConnections.get(userId);
			if (connection != null && !connection.isClosed()) {
				connection.close();
			}
		} catch (SQLException e) {
			log.error("Failed to close connection for user: " + userId);
		} finally {
			userConnections.remove(userId);
			userTransactionStatus.remove(userId);
		}
	}

	public boolean hasActiveTransaction(String userId) {
		return userTransactionStatus.getOrDefault(userId, false);
	}
}
