package br.edu.ads.fluxocaixa.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.ads.fluxocaixa.domain.Categoria;
import br.edu.ads.fluxocaixa.domain.Lancamento;
import br.edu.ads.fluxocaixa.domain.TipoLancamento;
import br.edu.ads.fluxocaixa.dto.FiltroLancamentos;
import br.edu.ads.fluxocaixa.dto.LancamentoRequest;
import br.edu.ads.fluxocaixa.dto.ResumoResponse;
import br.edu.ads.fluxocaixa.dto.ResumoResponse.TotalCategoria;
import br.edu.ads.fluxocaixa.exception.DadosInvalidosException;
import br.edu.ads.fluxocaixa.exception.LancamentoFechadoException;
import br.edu.ads.fluxocaixa.exception.LancamentoNaoEncontradoException;
import br.edu.ads.fluxocaixa.exception.RequisicaoInvalidaException;
import br.edu.ads.fluxocaixa.exception.SaldoInsuficienteException;
import br.edu.ads.fluxocaixa.repository.LancamentoRepository;
import br.edu.ads.fluxocaixa.repository.LancamentoSpecs;
import br.edu.ads.fluxocaixa.repository.TotalPorCategoriaETipo;

/** Regras de negócio dos lançamentos (RN-01 a RN-07). */
@Service
public class LancamentoService {

    public static final int DIAS_JANELA_EDICAO = 30;
    public static final int TAMANHO_PADRAO_PAGINA = 10;
    public static final int TAMANHO_MAXIMO_PAGINA = 50;
    public static final LocalDate DATA_MINIMA = LocalDate.of(2000, 1, 1);

    private final LancamentoRepository repository;
    private final Clock clock;

    public LancamentoService(LancamentoRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public Lancamento criar(LancamentoRequest dados) {
        validarData(dados.data());
        Lancamento novo = new Lancamento(dados.descricao(), normalizar(dados.valor()), dados.tipo(),
                dados.categoria(), dados.data(), Instant.now(clock));

        garantirSaldoNaoNegativo(saldoAtual().add(novo.efeitoNoSaldo()));
        return repository.save(novo);
    }

    @Transactional(readOnly = true)
    public Lancamento buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> new LancamentoNaoEncontradoException(id));
    }

    @Transactional
    public Lancamento atualizar(Long id, LancamentoRequest dados) {
        Lancamento existente = buscar(id);
        garantirAberto(existente);
        validarData(dados.data());

        // O saldo é lido antes de alterar a entidade, para a consulta não enxergar o valor novo.
        BigDecimal saldoSemEste = saldoAtual().subtract(existente.efeitoNoSaldo());
        existente.atualizar(dados.descricao(), normalizar(dados.valor()), dados.tipo(),
                dados.categoria(), dados.data());

        garantirSaldoNaoNegativo(saldoSemEste.add(existente.efeitoNoSaldo()));
        return repository.save(existente);
    }

    @Transactional
    public void excluir(Long id) {
        Lancamento existente = buscar(id);
        garantirAberto(existente);

        garantirSaldoNaoNegativo(saldoAtual().subtract(existente.efeitoNoSaldo()));
        repository.delete(existente);
    }

    @Transactional(readOnly = true)
    public Page<Lancamento> listar(FiltroLancamentos filtro, Integer pagina, Integer tamanho) {
        int p = pagina == null ? 0 : pagina;
        int t = tamanho == null ? TAMANHO_PADRAO_PAGINA : tamanho;
        if (p < 0) {
            throw new RequisicaoInvalidaException("O parâmetro page não pode ser negativo.");
        }
        if (t < 1 || t > TAMANHO_MAXIMO_PAGINA) {
            throw new RequisicaoInvalidaException(
                    "O parâmetro size deve estar entre 1 e " + TAMANHO_MAXIMO_PAGINA + ".");
        }
        validarPeriodo(filtro.dataInicio(), filtro.dataFim());

        Sort ordem = Sort.by(Sort.Order.desc("data"), Sort.Order.desc("id"));
        return repository.findAll(
                LancamentoSpecs.comFiltros(filtro.tipo(), filtro.categoria(), filtro.dataInicio(), filtro.dataFim()),
                PageRequest.of(p, t, ordem));
    }

    @Transactional(readOnly = true)
    public ResumoResponse resumo(LocalDate dataInicio, LocalDate dataFim) {
        validarPeriodo(dataInicio, dataFim);

        Map<Categoria, BigDecimal[]> porCategoria = new EnumMap<>(Categoria.class);
        BigDecimal totalEntradas = BigDecimal.ZERO;
        BigDecimal totalSaidas = BigDecimal.ZERO;

        for (TotalPorCategoriaETipo linha : repository.totaisPorCategoriaETipo(dataInicio, dataFim)) {
            BigDecimal[] totais = porCategoria.computeIfAbsent(linha.categoria(),
                    c -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
            if (linha.tipo() == TipoLancamento.ENTRADA) {
                totais[0] = totais[0].add(linha.total());
                totalEntradas = totalEntradas.add(linha.total());
            } else {
                totais[1] = totais[1].add(linha.total());
                totalSaidas = totalSaidas.add(linha.total());
            }
        }

        List<TotalCategoria> lista = porCategoria.entrySet().stream()
                .sorted(Comparator.comparing(e -> e.getKey().name()))
                .map(e -> new TotalCategoria(e.getKey(), normalizar(e.getValue()[0]), normalizar(e.getValue()[1])))
                .toList();

        return new ResumoResponse(normalizar(totalEntradas), normalizar(totalSaidas),
                normalizar(totalEntradas.subtract(totalSaidas)), lista);
    }

    // ---------------------------------------------------------------- regras

    /** RN-03: a data não pode ser futura nem anterior a 2000-01-01. */
    void validarData(LocalDate data) {
        if (data.isAfter(hoje())) {
            throw new DadosInvalidosException("data", "não pode ser futura");
        }
        if (data.isBefore(DATA_MINIMA)) {
            throw new DadosInvalidosException("data", "não pode ser anterior a 2000-01-01");
        }
    }

    /** RN-05: só lançamentos com data de até 30 dias atrás podem ser alterados ou excluídos. */
    void garantirAberto(Lancamento lancamento) {
        LocalDate limite = hoje().minusDays(DIAS_JANELA_EDICAO);
        if (lancamento.getData().isBefore(limite)) {
            throw new LancamentoFechadoException(DIAS_JANELA_EDICAO);
        }
    }

    /** RN-04: o saldo total nunca pode ficar negativo. */
    void garantirSaldoNaoNegativo(BigDecimal saldoResultante) {
        if (saldoResultante.signum() < 0) {
            throw new SaldoInsuficienteException();
        }
    }

    private void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RequisicaoInvalidaException("dataInicio não pode ser posterior a dataFim.");
        }
    }

    private BigDecimal saldoAtual() {
        return repository.somarPorTipo(TipoLancamento.ENTRADA)
                .subtract(repository.somarPorTipo(TipoLancamento.SAIDA));
    }

    private LocalDate hoje() {
        return LocalDate.now(clock);
    }

    private BigDecimal normalizar(BigDecimal valor) {
        return valor.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }
}
