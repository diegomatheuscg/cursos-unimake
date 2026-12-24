package br.com.gestaofinanceira.service;

import br.com.gestaofinanceira.dto.dashboard.DashboardSummaryResponse;
import br.com.gestaofinanceira.entity.Transacao;
import br.com.gestaofinanceira.entity.enums.TipoTransacao;
import br.com.gestaofinanceira.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiInsightServiceTest {

    private static final String REQUEST_URI =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent";

    @Test
    void retriesTemporaryFailuresAndReturnsTheInsight() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiInsightService service = new GeminiInsightService(
                builder.build(), new ObjectMapper(), "test-key", "gemini-4-hydrogen");

        server.expect(ExpectedCount.times(2), requestTo(REQUEST_URI))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(REQUEST_URI))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Mercado e feira")))
                .andRespond(withSuccess(
                        """
                                {"candidates":[{"content":{"parts":[{"text":"{\\"resumo\\":\\"Resumo\\",\\"observacoes\\":[],\\"sugestoes\\":[]}"}]}}]}
                                """,
                        MediaType.APPLICATION_JSON));

        var result = service.generate(
                "Pessoal",
                LocalDate.parse("2026-01-01"),
                LocalDate.parse("2026-01-31"),
                summary(),
                List.of(transaction("Mercado e feira")));

        assertThat(result.resumo()).isEqualTo("Resumo");
        server.verify();
    }

    @Test
    void explainsRateLimitInsteadOfSuggestingKeyOrModelChanges() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiInsightService service = new GeminiInsightService(
                builder.build(), new ObjectMapper(), "test-key", "gemini-4-hydrogen");

        server.expect(ExpectedCount.times(3), requestTo(REQUEST_URI))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> service.generate(
                "Pessoal",
                LocalDate.parse("2026-01-01"),
                LocalDate.parse("2026-01-31"),
                summary(),
                List.of()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("limite de uso")
                .hasMessageContaining("HTTP 429");
        server.verify();
    }

    @Test
    void reportsGeminiUnavailableAfterRetryingServiceErrors() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiInsightService service = new GeminiInsightService(
                builder.build(), new ObjectMapper(), "test-key", "gemini-4-hydrogen");

        server.expect(ExpectedCount.times(3), requestTo(REQUEST_URI))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> service.generate(
                "Pessoal",
                LocalDate.parse("2026-01-01"),
                LocalDate.parse("2026-01-31"),
                summary(),
                List.of()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("temporariamente indisponível")
                .hasMessageContaining("HTTP 503");
        server.verify();
    }

    private DashboardSummaryResponse summary() {
        return DashboardSummaryResponse.builder()
                .totalIncome(BigDecimal.ZERO)
                .totalExpense(BigDecimal.ZERO)
                .balance(BigDecimal.ZERO)
                .build();
    }

    private Transacao transaction(String description) {
        return Transacao.builder()
                .tipo(TipoTransacao.EXPENSE)
                .valor(new BigDecimal("25.50"))
                .data(LocalDate.parse("2026-01-12"))
                .descricao(description)
                .build();
    }
}
