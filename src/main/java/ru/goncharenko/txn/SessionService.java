package ru.goncharenko.txn;

import org.hibernate.HibernateError;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SessionService {
	private static final Logger log = LoggerFactory.getLogger(SessionService.class);
	private final SessionFactory sessionFactory;
	private final Map<String, Session> userSessions = new ConcurrentHashMap<>();
	private final Map<String, Transaction> userTransactions = new ConcurrentHashMap<>();
	private final Map<String, Boolean> userTransactionStatus = new ConcurrentHashMap<>();

	SessionService(SessionFactory sessionFactory) {
		this.sessionFactory = sessionFactory;
	}

	public Session getSessionForUser(String userId) {
		return userSessions.computeIfAbsent(userId, key -> {
			try {
				return sessionFactory.openSession();
			} catch (HibernateError e) {
				throw new RuntimeException("Failed to open session for user: " + userId, e);
			}
		});
	}

	public Transaction beginTransaction(String userId) {
		return userTransactions.computeIfAbsent(userId, key -> {
			Session session = getSessionForUser(userId);
			Transaction transaction = session.beginTransaction();
			userTransactionStatus.put(userId, true);
			return transaction;
		});
	}

	public void commitTransaction(String userId) throws SQLException {
		Transaction transaction = userTransactions.get(userId);
		if (transaction != null && transaction.isActive()) {
			transaction.commit();
			userTransactions.remove(userId);
			userTransactionStatus.remove(userId);
		}
	}

	public void rollbackTransaction(String userId) throws SQLException {
		Transaction transaction = userTransactions.get(userId);
		if (transaction != null && transaction.isActive()) {
			transaction.rollback();
			userTransactions.remove(userId);
			userTransactionStatus.remove(userId);
		}
	}

	public void closeUserSession(String userId) {
		try {
			Session session = userSessions.get(userId);
			if (session != null && session.isOpen()) {
				if (hasActiveTransaction(userId)) {
					rollbackTransaction(userId);
				}
				session.close();
				userSessions.remove(userId);
			}
		} catch (SQLException e) {
			log.error("Failed to close connection for user: " + userId);
		}
	}

	public void cleanupExpiredSessions() {
		userSessions.entrySet().removeIf(entry -> {
			Session session = entry.getValue();
			return !session.isOpen();
		});
	}

	public boolean hasActiveTransaction(String userId) {
		Transaction transaction = userTransactions.get(userId);
		return transaction != null && transaction.isActive();
	}
}
