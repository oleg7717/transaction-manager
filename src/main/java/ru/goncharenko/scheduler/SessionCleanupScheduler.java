package ru.goncharenko.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.goncharenko.txn.SessionService;

@Component
public class SessionCleanupScheduler {
	private final SessionService sessionService;

	public SessionCleanupScheduler(SessionService userSessionService) {
		this.sessionService = userSessionService;
	}

	@Scheduled(fixedRate = 300000)
	public void cleanupExpiredSessions() {
		sessionService.cleanupExpiredSessions();
	}
}
