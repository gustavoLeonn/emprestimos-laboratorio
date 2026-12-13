package io.github.gustavoleonn.lab;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
class LabService {
    private final EquipmentRepository equipment;
    private final LoanRepository loans;

    LabService(EquipmentRepository equipment, LoanRepository loans) {
        this.equipment = equipment;
        this.loans = loans;
    }

    List<EquipmentView> inventory() {
        return equipment.inventory();
    }

    EquipmentView item(long id) {
        return equipment.inventoryItem(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipamento não encontrado."));
    }

    List<LoanView> history() {
        return loans.history();
    }

    LoanView loan(long id) {
        return existingLoan(id).view();
    }

    @Transactional
    EquipmentView registerEquipment(String code, String name) {
        try {
            var registered = equipment.saveAndFlush(new Equipment(code, name));
            return new EquipmentView(registered.id(), registered.code(), registered.name(), null, null, null);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um equipamento com esse código.", exception);
        }
    }

    @Transactional
    LoanView lend(long equipmentId, String borrower) {
        var item = lockEquipment(equipmentId);
        if (loans.existsByEquipmentIdAndReturnedAtIsNull(equipmentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este equipamento já está emprestado.");
        }
        return loans.save(new Loan(item, borrower)).view();
    }

    @Transactional
    LoanView registerReturn(long loanId) {
        // Discover the equipment without loading a stale copy of the loan into this transaction.
        long equipmentId = loans.equipmentIdForLoan(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empréstimo não encontrado."));
        lockEquipment(equipmentId);
        var loan = existingLoan(loanId);
        if (loan.isReturned()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A devolução deste empréstimo já foi registrada.");
        }
        loan.registerReturn();
        return loan.view();
    }

    private Equipment lockEquipment(long id) {
        return equipment.lockById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipamento não encontrado."));
    }

    private Loan existingLoan(long id) {
        return loans.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empréstimo não encontrado."));
    }
}
