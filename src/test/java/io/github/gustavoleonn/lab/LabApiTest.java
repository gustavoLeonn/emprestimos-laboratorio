package io.github.gustavoleonn.lab;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:lab-test",
                "spring.jpa.hibernate.ddl-auto=create-drop"
        })
class LabApiTest {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @LocalServerPort
    private int port;

    private final JsonMapper json = new JsonMapper();

    @Test
    void registersLendsAndReturnsEquipmentAndKeepsHistory() throws Exception {
        long itemId = register(newCode());
        var lent = send(post("/api/emprestimos", Map.of("equipmentId", itemId, "borrower", "Equipe Atlas")));
        assertThat(lent.statusCode()).isEqualTo(201);
        long loanId = body(lent).path("id").asLong();
        assertThat(lent.headers().firstValue("Location")).contains("/api/emprestimos/" + loanId);

        var active = body(send(get("/api/equipamentos/" + itemId)));
        assertThat(active.path("activeLoanId").asLong()).isEqualTo(loanId);
        assertThat(active.path("borrower").asText()).isEqualTo("Equipe Atlas");

        var returned = send(post("/api/emprestimos/" + loanId + "/devolucao", null));
        assertThat(returned.statusCode()).isEqualTo(200);
        assertThat(body(returned).path("returnedAt").isTextual()).isTrue();
        assertThat(body(send(get("/api/equipamentos/" + itemId))).path("activeLoanId").isNull()).isTrue();
        assertThat(body(send(get("/api/emprestimos/" + loanId))).path("returnedAt").asText())
                .isEqualTo(body(returned).path("returnedAt").asText());
    }

    @Test
    void concurrentRequestsCanOnlyCreateOneActiveLoan() throws Exception {
        long itemId = register(newCode());
        var first = CLIENT.sendAsync(post("/api/emprestimos",
                Map.of("equipmentId", itemId, "borrower", "Equipe Leste")), HttpResponse.BodyHandlers.ofString());
        var second = CLIENT.sendAsync(post("/api/emprestimos",
                Map.of("equipmentId", itemId, "borrower", "Equipe Oeste")), HttpResponse.BodyHandlers.ofString());

        assertThat(new int[] { first.get().statusCode(), second.get().statusCode() })
                .containsExactlyInAnyOrder(201, 409);

        JsonNode history = body(send(get("/api/emprestimos")));
        var matching = history.valueStream().filter(loan -> loan.path("equipmentId").asLong() == itemId).toList();
        assertThat(matching).hasSize(1);
        assertThat(matching.getFirst().path("returnedAt").isNull()).isTrue();
    }

    @Test
    void equipmentCodeIsUniqueRegardlessOfCaseAndWhitespace() throws Exception {
        String code = newCode();
        register(code);
        var duplicate = send(post("/api/equipamentos", Map.of("code", " " + code.toLowerCase(Locale.ROOT) + " ",
                "name", "Osciloscópio de teste")));
        assertThat(duplicate.statusCode()).isEqualTo(409);
        assertThat(body(duplicate).path("detail").asText()).isEqualTo("Já existe um equipamento com esse código.");
    }

    @Test
    void anOldReturnCannotCloseANewerLoan() throws Exception {
        long itemId = register(newCode());
        var input = Map.of("equipmentId", itemId, "borrower", "Equipe Atlas");
        var firstLoan = send(post("/api/emprestimos", input));
        assertThat(firstLoan.statusCode()).isEqualTo(201);
        long firstId = body(firstLoan).path("id").asLong();
        var returnPath = "/api/emprestimos/" + firstId + "/devolucao";
        assertThat(send(post(returnPath, null)).statusCode()).isEqualTo(200);

        var nextLoan = send(post("/api/emprestimos", input));
        assertThat(nextLoan.statusCode()).isEqualTo(201);
        assertThat(send(post(returnPath, null)).statusCode()).isEqualTo(409);
        assertThat(body(send(get("/api/equipamentos/" + itemId))).path("activeLoanId").asLong())
                .isEqualTo(body(nextLoan).path("id").asLong());
    }

    @Test
    void rejectsInvalidInputsAndUnknownRecords() throws Exception {
        assertThat(send(post("/api/equipamentos", Map.of("code", "!", "name", " "))).statusCode()).isEqualTo(400);
        assertThat(send(post("/api/emprestimos", Map.of("equipmentId", 1, "borrower", " "))).statusCode()).isEqualTo(400);
        assertThat(send(post("/api/emprestimos",
                Map.of("equipmentId", Integer.MAX_VALUE, "borrower", "Equipe Atlas"))).statusCode()).isEqualTo(404);
        assertThat(send(post("/api/emprestimos/2147483647/devolucao", null)).statusCode()).isEqualTo(404);
    }

    private long register(String code) throws Exception {
        var result = send(post("/api/equipamentos", Map.of("code", code, "name", "Kit de teste")));
        assertThat(result.statusCode()).isEqualTo(201);
        long id = body(result).path("id").asLong();
        assertThat(result.headers().firstValue("Location")).contains("/api/equipamentos/" + id);
        return id;
    }

    private static String newCode() {
        return "LAB-" + UUID.randomUUID().toString().substring(0, 12);
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode body(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    private HttpRequest get(String path) {
        return request(path).GET().build();
    }

    private HttpRequest post(String path, Object body) {
        if (body == null) return request(path).POST(HttpRequest.BodyPublishers.noBody()).build();
        return request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
    }
}
