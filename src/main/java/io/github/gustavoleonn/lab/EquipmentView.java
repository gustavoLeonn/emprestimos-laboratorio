package io.github.gustavoleonn.lab;

import java.time.Instant;

public record EquipmentView(
        Long id, String code, String name, Long activeLoanId, String borrower, Instant borrowedAt
) {}
