package br.edu.ads.fluxocaixa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;

@ExtendWith(MockitoExtension.class)
class LancamentoServiceListagemTest {
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 9);
    private static final Clock CLOCK = Clock.fixed(HOJE.atTime(12, 0).atZone(FUSO).toInstant(), FUSO);

    @Mock
    private LancamentoRepository repository;

    private LancamentoService service;

    @BeforeEach
    void criarService() {
        service = new LancamentoService(repository, CLOCK);
    }

    @ParameterizedTest(name = "page {0} é recusada")
    @ValueSource(ints = { -1, -10 })
    @DisplayName("RN-07: número de página negativo é recusado sem consultar o repositório")
    @SuppressWarnings("unchecked")
    void deveRecusarListagem_quandoPaginaNegativa(int pagina) {
        assertThatThrownBy(() -> service.listar(FiltroLancamentos.vazio(), pagina, 10))
                .isInstanceOf(RequisicaoInvalidaException.class)
                .hasMessageContaining("page");

        verify(repository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("RN-07: página 0 e tamanho 1 e tamanho 50 são aceitos (limites da paginação)")
    @SuppressWarnings("unchecked")
    void deveAceitarListagem_nosLimitesDaPaginacao() {
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.listar(FiltroLancamentos.vazio(), 0, 1);
        service.listar(FiltroLancamentos.vazio(), 0, 50);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository, times(2)).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getAllValues()).extracting(Pageable::getPageSize).containsExactly(1, 50);
        assertThat(pageable.getAllValues()).allSatisfy(p -> assertThat(p).isInstanceOf(PageRequest.class));
    }

    @Test
    @DisplayName("RF-02: período com só dataInicio é aceito")
    @SuppressWarnings("unchecked")
    void deveAceitarListagem_quandoSoDataInicioFoiInformada() {
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        FiltroLancamentos filtro = new FiltroLancamentos(null, null, HOJE.minusDays(5), null);

        service.listar(filtro, 0, 10);

        verify(repository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("RF-02: período com só dataFim é aceito")
    @SuppressWarnings("unchecked")
    void deveAceitarListagem_quandoSoDataFimFoiInformada() {
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        FiltroLancamentos filtro = new FiltroLancamentos(null, null, null, HOJE);

        service.listar(filtro, 0, 10);

        verify(repository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("RF-02: período com dataInicio igual a dataFim é aceito")
    @SuppressWarnings("unchecked")
    void deveAceitarListagem_quandoDataInicioEhIgualADataFim() {
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        FiltroLancamentos filtro = new FiltroLancamentos(null, null, HOJE, HOJE);

        service.listar(filtro, 0, 10);

        verify(repository).findAll(any(Specification.class), any(Pageable.class));
    }
}
