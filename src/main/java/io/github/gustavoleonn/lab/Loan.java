package io.github.gustavoleonn.lab;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "loan", indexes = @Index(
        name = "loan_equipment_returned_idx", columnList = "equipment_id,returned_at"))
class Loan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Column(nullable = false, length = 80)
    private String borrower;

    @Column(nullable = false)
    private Instant borrowedAt;

    @Column(name = "returned_at")
    private Instant returnedAt;

    protected Loan() {}

    Loan(Equipment equipment, String borrower) {
        this.equipment = equipment;
        this.borrower = borrower;
        this.borrowedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    boolean isReturned() {
        return returnedAt != null;
    }

    void registerReturn() {
        returnedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    LoanView view() {
        return new LoanView(id, equipment.id(), equipment.code(), equipment.name(), borrower, borrowedAt, returnedAt);
    }
}
