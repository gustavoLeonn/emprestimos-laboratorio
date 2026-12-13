package io.github.gustavoleonn.lab;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface EquipmentRepository extends JpaRepository<Equipment, Long> {
    String INVENTORY = """
            select new io.github.gustavoleonn.lab.EquipmentView(
                e.id, e.code, e.name, l.id, l.borrower, l.borrowedAt)
            from Equipment e
            left join Loan l on l.equipment = e and l.returnedAt is null
            """;

    @Query(INVENTORY + " order by e.name, e.code")
    List<EquipmentView> inventory();

    @Query(INVENTORY + " where e.id = :id")
    Optional<EquipmentView> inventoryItem(@Param("id") long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Equipment e where e.id = :id")
    Optional<Equipment> lockById(@Param("id") long id);
}
