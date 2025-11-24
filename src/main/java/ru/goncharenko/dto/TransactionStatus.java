package ru.goncharenko.dto;

import lombok.Getter;

import java.time.Instant;

@Getter
public class TransactionStatus {
	private final String userId;
	private final boolean sessionOpen;
	private final boolean transactionActive;
	private final String timestamp;

	public TransactionStatus(String userId, boolean sessionOpen, boolean transactionActive) {
		this.userId = userId;
		this.transactionActive = transactionActive;
		this.sessionOpen = sessionOpen;
		this.timestamp = Instant.now().toString();
	}
}
