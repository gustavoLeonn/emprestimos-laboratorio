package io.github.gustavoleonn.lab;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface LoanRepository extends JpaRepository<Loan, Long> {
    boolean existsByEquipmentIdAndReturnedAtIsNull(long equipmentId);

    @Query("select l.equipment.id from Loan l where l.id = :id")
    Optional<Long> equipmentIdForLoan(@Param("id") long id);

    @Query("""
            select new io.github.gustavoleonn.lab.LoanView(
                l.id, e.id, e.code, e.name, l.borrower, l.borrowedAt, l.returnedAt)
            from Loan l join l.equipment e
            order by l.borrowedAt desc, l.id desc
            """)
    List<LoanView> history();
}
