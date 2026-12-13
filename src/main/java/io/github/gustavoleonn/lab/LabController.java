package io.github.gustavoleonn.lab;

import java.net.URI;
import java.util.List;
import java.util.Locale;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class LabController {
    private final LabService lab;

    LabController(LabService lab) {
        this.lab = lab;
    }

    @GetMapping("/equipamentos")
    List<EquipmentView> inventory() {
        return lab.inventory();
    }

    @GetMapping("/equipamentos/{id}")
    EquipmentView item(@PathVariable long id) {
        return lab.item(id);
    }

    @PostMapping("/equipamentos")
    ResponseEntity<EquipmentView> register(@Valid @RequestBody EquipmentInput input) {
        var item = lab.registerEquipment(input.code(), input.name());
        return ResponseEntity.created(URI.create("/api/equipamentos/" + item.id())).body(item);
    }

    @GetMapping("/emprestimos")
    List<LoanView> history() {
        return lab.history();
    }

    @GetMapping("/emprestimos/{id}")
    LoanView loan(@PathVariable long id) {
        return lab.loan(id);
    }

    @PostMapping("/emprestimos")
    ResponseEntity<LoanView> lend(@Valid @RequestBody LoanInput input) {
        var loan = lab.lend(input.equipmentId(), input.borrower());
        return ResponseEntity.created(URI.create("/api/emprestimos/" + loan.id())).body(loan);
    }

    @PostMapping("/emprestimos/{id}/devolucao")
    LoanView returnItem(@PathVariable long id) {
        return lab.registerReturn(id);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validationError(MethodArgumentNotValidException exception) {
        String detail = exception.getBindingResult().getFieldErrors().getFirst().getDefaultMessage();
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail domainError(ResponseStatusException exception) {
        return ProblemDetail.forStatusAndDetail(exception.getStatusCode(), exception.getReason());
    }

    record EquipmentInput(
            @NotBlank(message = "Informe o código do equipamento.")
            @Pattern(regexp = "[A-Z0-9][A-Z0-9-]{1,23}",
                    message = "O código deve ter de 2 a 24 letras, números ou hífens e começar com letra ou número.")
            String code,
            @NotBlank(message = "Informe o nome do equipamento.")
            @Size(max = 100, message = "O nome do equipamento deve ter até 100 caracteres.")
            String name
    ) {
        EquipmentInput {
            code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
            name = name == null ? null : name.strip();
        }
    }

    record LoanInput(
            @NotNull(message = "Selecione um equipamento.")
            @Positive(message = "Selecione um equipamento válido.")
            Long equipmentId,
            @NotBlank(message = "Informe o responsável pelo empréstimo.")
            @Size(max = 80, message = "O nome do responsável deve ter até 80 caracteres.")
            String borrower
    ) {
        LoanInput {
            borrower = borrower == null ? null : borrower.strip();
        }
    }
}
