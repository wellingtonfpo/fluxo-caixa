# Relatório de Testes — FluxoCaixa (Grupo 05)

**Equipe:** Davy, Kauan e Emanuel · **Disciplina:** Testes e Qualidade de Software (ADS) · **Branch:** `grupo05`

## 1. Estratégia de testes

A estratégia do grupo seguiu a pirâmide de testes completa (**T1 a T7**), concentrando o maior volume de casos-limite na base unitária (rápida e determinística) e reservando integração e E2E para contratos de persistência, HTTP, serialização e fluxos ponta a ponta:

- **T1 — Unitário Back-end (Davy, 41 métodos / 62 execuções, 7 `@ParameterizedTest`):** sem contexto Spring. `LancamentoTest` testa a entidade pura; `LancamentoRequestValidationTest` valida RN-01 e RN-02 diretamente com `Validation.buildDefaultValidatorFactory()`; `LancamentoServiceTest` testa regras de negócio e precedência com `LancamentoRepository` mockado via Mockito e tempo determinístico via `Clock.fixed` (`America/Sao_Paulo`).
- **T2 — Integração de Persistência (Davy, 10 testes):** `@DataJpaTest` contra H2 real, **sem mocks**, validando queries JPQL/Criteria (`LancamentoSpecs`, `somarPorTipo`, `totaisPorCategoriaETipo`), extremos inclusivos de datas, ordenação `RN-07` e paginação parcial.
- **T3 — Integração Camada Web (Kauan, 25 testes):** `@WebMvcTest(LancamentoController.class)` + `MockMvc` com `@MockitoBean LancamentoService` para isolar roteamento, serialização JSON, `Location`, Bean Validation e mapeamento no `GlobalExceptionHandler` (400, 404, 405, 415, 422 e 500 sem vazar detalhes).
- **T4 — Integração Aplicação Completa (Kauan, 11 cenários):** `@SpringBootTest` + `MockMvc` + H2 real, substituindo **apenas** o `Clock` via `@TestConfiguration` (`@Bean @Primary`), mais `TestSupportResetE2eProfileTest` (`@ActiveProfiles("e2e")`) para validar `/api/test/reset`.
- **T5 — Unitário Front-end (Emanuel, 126 casos):** Vitest 5, Testing Library e `userEvent` em jsdom. `utils/*` sem mocks; `lancamentosApi` com `fetch` substituído por `vi.stubGlobal`; `useLancamentos` com módulo da API mockado (`vi.mock`); componentes isolados com callbacks `vi.fn()`, localizados por `role` e `label`. Relógio fixo via `vi.useFakeTimers({ toFake: ['Date'] })` para RN-03/RN-05 e normalização do espaço não separável (`U+00A0`) de moeda nos builders (`src/test/builders.ts`).
- **T6 — Integração Front-end com MSW (Emanuel, 12 cenários):** `PaginaLancamentos` completa sem mocks de módulo, interceptando `fetch` com handlers MSW **stateful** (`src/test/handlers.ts`) em memória.
- **T7 — E2E Selenium (Kauan, 10 cenários):** Selenium WebDriver 4 + Chrome contra back-end (`e2e`) e front-end (`preview`), sem mocks, estendendo `BaseE2ETest`, com massa preparada via `ApiE2E`, esperas explícitas (`WebDriverWait`, zero `Thread.sleep`) e 3 Page Objects (`PaginaLancamentosPage`, `DialogoEdicaoPage`, `DialogoConfirmacaoPage`).

## 2. Matriz de rastreabilidade

| Requisito | Testes do Back-end e E2E (classe › método) | Testes do Front-end (`frontend/src/` › título) |
|---|---|---|
| **RF-01** Registrar | `LancamentoServiceTest` › `deveCriarEntradaComValorNormalizadoEInstanteDoClock_quandoDadosValidos`; `LancamentoRequestValidationTest` › `deveAceitarRequisicaoCompletaValida`, `deveRejeitarCamposObrigatoriosNulos_quandoTipoCategoriaOuDataForemNulos`; `LancamentoControllerWebMvcTest` › `postDeveRetornar201ComLocationECorpo`; `LancamentoIntegrationTest` › `fluxoCrudCompletoDevePreservarCriadoEmEExcluir`; `FluxoCaixaE2ETest` › `deveRegistrarEntradaAtualizandoListaEResumo`, `deveRegistrarSaidaReducandoSaldo` | `pages/PaginaLancamentos.test.tsx` › cria um lançamento: atualiza tabela e resumo…; `components/FormularioLancamento.test.tsx` › normaliza os dados no envio…; bloqueia o envio e mostra um erro por campo…; `api/lancamentosApi.test.ts` › criarLancamento usa POST |
| **RF-02** Listar/filtrar/paginar | `LancamentoServiceTest` › `deveListarComPaginacaoPadraoEOrdenacaoDecrescentePorDataEId_quandoPaginaETamanhoNulos`, `deveRecusarListagem_quandoDataInicioForPosteriorADataFim`; `LancamentoRepositoryTest` › `deveFiltrarPorTipoCategoriaEPeriodoCombinados`, `deveIncluirExtremosDeDataInicioEDataFimNoFiltro`, `devePaginarCorretamenteComUltimaPaginaParcial`; `LancamentoControllerWebMvcTest` › `getListarDeveRetornar200ComEstruturaDaPagina`, `getListarDeveRepassarTodosOsParametros`; `LancamentoIntegrationTest` › `filtrosCombinadosDevemSerAplicadosSobreMassaReal`; `FluxoCaixaE2ETest` › `deveFiltrarPorTipoEPorPeriodoELimparFiltros` | `pages/PaginaLancamentos.test.tsx` › aplica filtros nas requisições…; navega entre páginas…; `components/FiltrosLancamentos.test.tsx` (7); `components/Paginacao.test.tsx` (6); `components/TabelaLancamentos.test.tsx` (7); `api/lancamentosApi.test.ts` › montarQuery, listarLancamentos |
| **RF-03** Consultar por id | `LancamentoServiceTest` › `deveRetornarLancamento_quandoIdExistir`, `deveLancarExcecaoNaoEncontrado_quandoIdNaoExistir`; `LancamentoControllerWebMvcTest` › `getBuscarDeveRetornar200`, `getBuscarInexistenteDeveRetornar404`; `LancamentoIntegrationTest` › `fluxoCrudCompletoDevePreservarCriadoEmEExcluir` | Não aplicável ao front-end (sem tela de consulta por id) |
| **RF-04** Editar | `LancamentoTest` › `deveAtualizarCamposEditaveisPreservandoCriadoEm_quandoAtualizarForChamado`; `LancamentoServiceTest` › `deveLancarNaoEncontradoAntesDeOutrasRegras_quandoAtualizarIdInexistente`; `LancamentoControllerWebMvcTest` › `putDeveRetornar200`, `putComBeanValidationDeveRetornar400Validacao`, `putNaoEncontradoDeveRetornar404`; `LancamentoIntegrationTest` › `fluxoCrudCompletoDevePreservarCriadoEmEExcluir`; `FluxoCaixaE2ETest` › `deveEditarLancamentoViaModal` | `pages/PaginaLancamentos.test.tsx` › edita pelo diálogo modal e atualiza tabela e cartões de resumo; `components/FormularioLancamento.test.tsx` › modo edição…; `api/lancamentosApi.test.ts` › atualizarLancamento usa PUT |
| **RF-05** Excluir | `LancamentoServiceTest` › `devePermitirExclusaoDeSaida_quandoDentroDaJanela`, `deveLancarNaoEncontrado_quandoExcluirIdInexistente`; `LancamentoControllerWebMvcTest` › `deleteDeveRetornar204SemCorpo`, `deleteNaoEncontradoDeveRetornar404`; `LancamentoIntegrationTest` › `fluxoCrudCompletoDevePreservarCriadoEmEExcluir`; `FluxoCaixaE2ETest` › `deveExcluirLancamentoAposConfirmacao`, `deveManterLancamentoQuandoCancelarExclusao` | `pages/PaginaLancamentos.test.tsx` › exclui após confirmar e volta à página anterior…; não exclui quando o usuário cancela…; `components/DialogoConfirmacao.test.tsx` (7); `api/lancamentosApi.test.ts` › excluirLancamento trata 204 |
| **RF-06** Resumo | `LancamentoServiceTest` › `deveCalcularResumoComPrecisaoBigDecimalEOrdenarCategoriasAlfabeticamente`, `deveRetornarResumoZeradoEListaVazia_quandoNaoHouverLancamentos`; `LancamentoRepositoryTest` › `deveAgruparTotaisPorCategoriaETipoSemPeriodo`, `deveRespeitarExtremosInclusivosEmTotaisPorCategoriaETipoComPeriodo`; `LancamentoControllerWebMvcTest` › `resumoDeveRetornar200ComTotaisEPorCategoria`, `resumoComPeriodoInvalidoDeveRetornar400`; `LancamentoIntegrationTest` › `evolucaoDoSaldoEmMultiplasOperacoesDeveConferirResumo`, `resumoFiltradoDeveIgnorarTipoCategoriaPageESize` | `components/CartoesResumo.test.tsx` (5); `hooks/useLancamentos.test.ts` › envia todos os filtros à listagem, mas só o período ao resumo; `pages/PaginaLancamentos.test.tsx` › mostra o estado de carregamento e depois a lista e os cartões…; cenário de filtros |
| **RF-07** Interface web | `FluxoCaixaE2ETest` (todos os 10 cenários ponta a ponta no Chrome) e `TestSupportResetE2eProfileTest` › `resetDeveRetornar204EZerarBase` | Toda a suíte T5 de componentes (`CartoesResumo`, `FormularioLancamento`, `FiltrosLancamentos`, `TabelaLancamentos`, `Paginacao`, `DialogoConfirmacao`) e T6 completa (`PaginaLancamentos.test.tsx`) |
| **RN-01** Trim e tamanho da descrição | `LancamentoRequestValidationTest` › `deveApararEspacosNasPontasDaDescricaoNoConstrutor`, `deveAceitarDescricaoNosLimitesValidos`, `deveRejeitarDescricaoInvalida`; `LancamentoServiceTest` › `deveCriarEntradaComValorNormalizadoEInstanteDoClock_quandoDadosValidos`; `LancamentoIntegrationTest` › `trimERn02DevemSerIntegrados` | `utils/validacao.test.ts` › descrição (RN-01) e `paraEntrada` apara a descrição; `components/FormularioLancamento.test.tsx` › normaliza os dados no envio |
| **RN-02** Valor positivo ≤ 2 casas | `LancamentoRequestValidationTest` › `deveAceitarValorNosLimitesValidos`, `deveRejeitarValorInvalido`; `LancamentoIntegrationTest` › `trimERn02DevemSerIntegrados`; `FluxoCaixaE2ETest` › `deveValidarFormularioSemCriarRegistro` | `utils/validacao.test.ts` › `converterValor` e valor (RN-02); `components/FormularioLancamento.test.tsx` › recusa valor com 3 casas decimais |
| **RN-03** Data válida (`Clock`) | `LancamentoServiceTest` › `deveAceitarDatasValidasAoCriar`, `deveRecusarDatasInvalidasAoCriar`, `devePriorizarValidacaoDeDataSobreSaldo_quandoCriarComDataFuturaESaldoNegativo`; `LancamentoControllerWebMvcTest` › `postDadosInvalidosDeveRetornar400ValidacaoComErros` | `utils/validacao.test.ts` › data (RN-03): hoje aceita, amanhã recusada, 2000-01-01 aceita, 1999-12-31 recusada |
| **RN-04** Saldo ≥ 0 | `LancamentoTest` › `deveRetornarValorPositivoNoEfeitoNoSaldo_quandoLancamentoForEntrada`, `deveRetornarValorNegativoNoEfeitoNoSaldo_quandoLancamentoForSaida`; `LancamentoServiceTest` › `devePermitirSaida_quandoSaldoResultanteForExatamenteZero`, `deveRecusarSaida_quandoSaldoResultanteForNegativoEmUmCentavo`, `deveRecusarAtualizacao_quandoTrocarEntradaPorSaidaDeixarSaldoNegativo`, `deveRecusarExclusaoDeEntrada_quandoSustentaSaidasExistentes`; `LancamentoRepositoryTest` › `deveRetornarZeroNaSomaPorTipoENullNaSomaBruta_quandoTabelaVazia`; `LancamentoControllerWebMvcTest` › `postSaldoInsuficienteDeveRetornar422`, `putSaldoInsuficienteDeveRetornar422`, `deleteSaldoInsuficienteDeveRetornar422`; `LancamentoIntegrationTest` › `entradaECobrancaAteZeroDevemSerAceitasSaidaUmCentavoDeveSerRecusada`, `deleteEPutDevemImpederSaldoNegativo`; `FluxoCaixaE2ETest` › `deveRecusarSaidaMaiorQueSaldo` | `pages/PaginaLancamentos.test.tsx` › exibe o 422 SALDO_INSUFICIENTE no alerta do formulário…; mostra em mensagem-erro-acao o 422 devolvido ao excluir; `components/FormularioLancamento.test.tsx` › exibe a mensagem de uma ApiError |
| **RN-05** Janela de 30 dias | `LancamentoServiceTest` › `deveAtualizarLancamento_quandoDataExistenteTiverExatamente30Dias`, `deveRecusarAtualizacao_quandoDataExistenteTiver31Dias`, `devePermitirAlterarDataParaMaisDe30DiasAtras_quandoLancamentoExistenteAindaEstiverAberto`, `deveRecusarExclusao_quandoLancamentoTiver31Dias`, `devePriorizarJanelaDeEdicaoSobreDataESaldo_quandoAtualizarLancamentoFechadoComDataFutura`; `LancamentoControllerWebMvcTest` › `putLancamentoFechadoDeveRetornar422`, `deleteLancamentoFechadoDeveRetornar422`; `LancamentoIntegrationTest` › `limiteDe30DiasPermitidoE31DiasFechado`; `FluxoCaixaE2ETest` › `deveDesabilitarAcoesCom31Dias` | `utils/datas.test.ts` › `lancamentoFechado`: 29, 30 e 31 dias; `components/TabelaLancamentos.test.tsx` › habilita as ações até 30 dias…; desabilita as ações, com title explicativo, acima de 30 dias |
| **RN-06** Categorias ordenadas | `LancamentoServiceTest` › `deveCalcularResumoComPrecisaoBigDecimalEOrdenarCategoriasAlfabeticamente`, `deveRetornarResumoZeradoEListaVazia_quandoNaoHouverLancamentos`; `LancamentoRepositoryTest` › `deveAgruparTotaisPorCategoriaETipoSemPeriodo`, `deveRetornarListaVaziaEmTotaisPorCategoriaETipo_quandoTabelaVazia`; `LancamentoControllerWebMvcTest` › `resumoDeveRetornar200ComTotaisEPorCategoria` | Verificada no back-end (UI não lista categorias; MSW apenas espelha ordenação alfabética) |
| **RN-07** Ordenação e paginação | `LancamentoServiceTest` › `deveListarComPaginacaoPadraoEOrdenacaoDecrescentePorDataEId_quandoPaginaETamanhoNulos`, `deveAceitarTamanhosLimiteDePagina_quandoUmECinquenta`, `deveRecusarParametrosDePaginacaoInvalidos`; `LancamentoRepositoryTest` › `deveOrdenarPorDataDecrescenteEDesempatarPorIdDecrescente`, `devePaginarCorretamenteComUltimaPaginaParcial`; `LancamentoControllerWebMvcTest` › `getListarComParametroInvalidoDeveRetornar400`; `LancamentoIntegrationTest` › `paginacaoOrdenacaoEDesempateDevemSeguirRn07`; `FluxoCaixaE2ETest` › `deveNavegarEntrePaginas` | `pages/PaginaLancamentos.test.tsx` › navega entre páginas (page/size) e retorno automático à página anterior |

## 3. Técnicas de projeto de casos

### 3.1 Partição de equivalência — campo **valor** (RN-02), `validarFormulario` / `converterValor`

O texto digitado cai em uma de seis classes. Um representante por classe basta para o comportamento, e as fronteiras entre elas estão na tabela 3.2.

| Classe | Descrição | Representante | Resultado esperado |
|---|---|---|---|
| V1 (válida) | Positivo, até 2 casas, ≤ 999999999.99 | `10,5` | sem erro |
| I1 (inválida) | Vazio ou só espaços | `` / `   ` | "é obrigatório" |
| I2 (inválida) | Zero ou negativo | `0`, `0,00`, `-10` | "deve ser maior que zero" |
| I3 (inválida) | Mais de 2 casas decimais | `10,999`, `0.001` | "informe um número com até 2 casas decimais" |
| I4 (inválida) | Não numérico ou com separador de milhar | `abc`, `1.234,56` | "informe um número com até 2 casas decimais" |
| I5 (inválida) | Acima do máximo | `1000000000.00` | "deve ser no máximo 999999999.99" |

### 3.2 Valores-limite

**Descrição (RN-01, após `trim`):** `aa` (2, erro), `aaa` (3, válido), `a` × 100 (100, válido), `a` × 101 (101, erro), `"  ab  "` (2 após trim, erro), `"  abc  "` (3 após trim, válido), vazia / só espaços (erro).

**Valor (RN-02):** `-0,01` (erro), `0` / `0,00` (erro), `0,01` (válido mínimo), `999999999.99` (válido máximo), `1000000000.00` (erro), `10,999` (erro — nunca arredonda).

**Data (RN-03) e janela de edição (RN-05)**, com `HOJE` fixado via `Clock` (ou `vi.setSystemTime`): `HOJE` (válida), `HOJE + 1d` (erro futura), `2000-01-01` (válida), `1999-12-31` (erro anterior a 2000-01-01), `HOJE - 29d` (aberto), `HOJE - 30d` (aberto no limite), `HOJE - 31d` (fechado — 422 / botões desabilitados).

## 4. Resultados

### 4.1 Consolidado da suíte (`grupo05`)

| Grupo | Escopo | Quantidade | Mínimo | Status |
|---|---|---|---|---|
| **T1** | Unitário back-end (`LancamentoTest`, `LancamentoRequestValidationTest`, `LancamentoServiceTest`) | **41 métodos** (62 execuções, 7 `@ParameterizedTest`) | 25 (≥ 3 param.) | Aprovado |
| **T2** | Persistência (`LancamentoRepositoryTest`, `@DataJpaTest`) | **10 testes** | 8 | Aprovado |
| **T3** | Camada web (`LancamentoControllerWebMvcTest`, `@WebMvcTest`) | **25 testes** | 15 | Aprovado (em JDK 21) |
| **T4** | Integração completa (`LancamentoIntegrationTest` + `TestSupportResetE2eProfileTest`) | **11 cenários** | 10 | Aprovado |
| **T5** | Unitário front-end (11 arquivos `*.test.ts(x)`) | **126 casos** | 25 | Aprovado |
| **T6** | Integração front-end (`PaginaLancamentos.test.tsx` + MSW) | **12 cenários** | 10 | Aprovado |
| **T7** | E2E Selenium (`FluxoCaixaE2ETest` + 3 Page Objects) | **10 cenários** | 8 | Aprovado |

### 4.2 Cobertura e tempos observados

- **Front-end (`cd frontend && npm run test:coverage`):** Vitest 5.1.2 (v8), 12 arquivos / 138 testes aprovados em **10,41 s** (3 execuções seguidas verdes): **97,69% linhas (212/217)**, **95,42% ramos (146/153)**, 97,34% statements (220/226), 95,94% functions (71/74) — metas: ≥ 80% linhas e ≥ 70% ramos.
- **Back-end (`cd backend && mvn verify` em JDK 21):** JaCoCo reportando **99,5% linhas (192/193)**, **95% ramos (45/47)**, 99% instruções e 100% métodos/classes antes do acréscimo de T2 e dos 4 casos extras de T3 — metas: ≥ 85% linhas e ≥ 75% ramos. Tempo da execução conjunta T1+T2+T4 (`83` execuções): **18,38 s**. *(Nota: em JDK 25, Mockito inline não mocka `LancamentoService` em T3; a execução da banca deve usar **JDK 21**, conforme especificado no `README.md`.)*

> **Print do JaCoCo (gerado em `backend/target/site/jacoco/index.html`):**
> <img width="1096" height="294" alt="PRINT FLUXO CAIXA" src="https://github.com/user-attachments/assets/5ebba2f4-0675-4235-8bf9-58b2295f7173" />

> **Print do Vitest (`cd frontend && npm run test:coverage`):**
>
> ![Cobertura Vitest Front-end](./img/vitest-coverage.png)

## 5. Experimentos de sabotagem

Todas as mutações abaixo foram aplicadas temporariamente no código de produção, executadas para confirmar detecção pela suíte e **revertidas com `git checkout --`**:

| # | Autor | Mutação aplicada em produção | Testes que ficaram vermelhos |
|---|---|---|---|
| 1 | Emanuel | `frontend/src/utils/datas.ts`: `>` → `>=` em `lancamentoFechado` (RN-05) | 3 falhas em T5: `TabelaLancamentos` (ações até 30 dias) e `datas.test.ts` (limite exato de 30 dias e `hojeIso()` padrão) |
| 2 | Emanuel | `frontend/src/utils/validacao.ts`: `\d{1,2}` → `\d+` em `converterValor` (RN-02) | 5 falhas em T5: `converterValor`, `validarFormulario` e `FormularioLancamento` (rejeição de 3 casas decimais) |
| 3 | Kauan | `LancamentoService.garantirAberto`: `isBefore(limite)` → `isAfter(limite)` (RN-05) | Falha no cenário de 31 dias (não lançou `LancamentoFechadoException`, seguindo até `saldoAtual()`) |
| 4 | Davy | `LancamentoRequest` (construtor compacto): removida chamada `.strip()` (RN-01) | **6 falhas em 59 execuções de T1:** `LancamentoRequestValidationTest` (`deveApararEspacosNasPontasDaDescricaoNoConstrutor`, `deveAceitarDescricaoNosLimitesValidos` [100 chars com espaços], `deveRejeitarDescricaoInvalida` [2 casos: `"   "` e `"  Ab  "`]) e `LancamentoServiceTest` (`deveCriarEntradaComValorNormalizadoEInstanteDoClock_quandoDadosValidos`, `deveAtualizarLancamento_quandoDataExistenteTiverExatamente30Dias`) |

## 6. Defeitos, ambiguidades e limitações

- **Nenhuma divergência crítica** que quebrasse o contrato foi encontrada entre enunciado e aplicação; portanto, não há testes `@Disabled` ou `it.skip`.
- **Precedência do `@Valid` no `PUT /api/lancamentos/{id}`:** no `LancamentoController`, o Bean Validation roda antes de `LancamentoService.atualizar`. Assim, `PUT` com corpo inválido para `id` inexistente devolve `400 VALIDACAO` antes da verificação `404 NAO_ENCONTRADO` do serviço (`404 → RN-05 → RN-03 → RN-04`).
- **Separador de milhar na UI:** a validação do cliente rejeita `1.234,56`, conforme implementado em `validacao.ts`; o enunciado apenas exige até 2 casas decimais. Documentado em `validacao.test.ts`.
- **Limitações de ambiente e escopo:**
  - Os testes de persistência e integração rodam sobre **H2 em memória**, não exercitando dialeto/locks de um SGBD relacional de produção.
  - Não foram testadas condições de corrida (requisições concorrentes simultâneas violando `RN-04`) nem regressão visual/CSS (desabilitado no Vitest).
  - No MSW 3 (`PaginaLancamentos.test.tsx`), requisições em paralelo não garantem ordem de chegada; os testes filtram a requisição correspondente ao critério esperado e usam `onUnhandledFrame` (opção do MSW 3).

## 7. Uso de IA

- **Ferramentas utilizadas:** **Claude** (apoio à escrita e revisão dos testes T3, T4, T5, T6 e T7) e **Google Antigravity / Gemini** (planejamento da divisão entre os 3 integrantes, implementação e revisão de T1 e T2, experimento de sabotagem RN-01 e consolidação deste relatório).
- **Forma de validação:** todos os casos gerados foram conferidos item a item contra a especificação das seções 3 e 4 do enunciado (limites, códigos de erro e ordem de precedência), validados pela execução real das suítes (`mvn test`/`mvn verify`, Vitest com cobertura e compilação/execução E2E), pela cobertura JaCoCo/v8 e pelos 4 experimentos de sabotagem com mutação manual.
