package ru.goncharenko.dto;

import lombok.Getter;

import java.time.Instant;

@Getter
public class TransactionStatus {
	private String userId;
	private boolean sessionOpen;
	private boolean transactionActive;
	private String timestamp;

	public TransactionStatus(String userId, boolean sessionOpen, boolean transactionActive) {
		this.userId = userId;
		this.transactionActive = transactionActive;
		this.sessionOpen = sessionOpen;
		this.timestamp = Instant.now().toString();
	}
}
