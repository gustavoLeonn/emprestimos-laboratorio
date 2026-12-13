package io.github.gustavoleonn.lab;

import java.time.Instant;

public record LoanView(
        Long id, Long equipmentId, String code, String name, String borrower, Instant borrowedAt, Instant returnedAt
) {}
