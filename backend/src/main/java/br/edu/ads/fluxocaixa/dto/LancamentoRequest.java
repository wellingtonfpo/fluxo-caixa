package br.edu.ads.fluxocaixa.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST e PUT. A descrição é aparada (RN-01) já na construção do objeto.
 * As regras que dependem do relógio (RN-03) são verificadas no serviço.
 */
public record LancamentoRequest(
        @NotNull(message = "é obrigatória")
        @Size(min = 3, max = 100, message = "deve ter entre 3 e 100 caracteres")
        String descricao,

        @NotNull(message = "é obrigatório")
        @DecimalMin(value = "0", inclusive = false, message = "deve ser maior que zero")
        @DecimalMax(value = "999999999.99", message = "deve ser no máximo 999999999.99")
        @Digits(integer = 10, fraction = 2, message = "deve ter no máximo 2 casas decimais")
        BigDecimal valor,

        @NotNull(message = "é obrigatório")
        TipoLancamento tipo,

        @NotNull(message = "é obrigatória")
        Categoria categoria,

        @NotNull(message = "é obrigatória")
        LocalDate data) {

    public LancamentoRequest {
        descricao = descricao == null ? null : descricao.strip();
    }
}
