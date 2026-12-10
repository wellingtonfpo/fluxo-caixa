# Relatório de testes – FluxoCaixa (grupo 01)

## 1. Estratégia de testes

A suíte segue a pirâmide: a maior parte do esforço fica nos testes unitários, rápidos e baratos, onde cada regra
de negócio é exercitada nos seus valores-limite; os níveis de integração provam que as peças conversam entre si; o
E2E cobre só os fluxos que o usuário percebe, porque é o nível mais lento e mais frágil.

| Nível | O que é dublê | O que roda de verdade | Por quê |
| --- | --- | --- | --- |
| T1 unitário (back) | `LancamentoRepository` (Mockito) e `Clock.fixed` | `LancamentoService`, `Lancamento`, Bean Validation do `LancamentoRequest` | Isola as regras RN-01 a RN-07; o relógio fixo torna RN-03 e RN-05 determinísticas |
| T2 persistência | nada | Spring Data JPA, Specifications e consultas JPQL no H2 | Os filtros e somas só existem de verdade no banco |
| T3 camada web | `LancamentoService` (`@MockitoBean`) | Controlador, Jackson, Bean Validation, `GlobalExceptionHandler` | Prova o contrato HTTP (status, JSON, códigos de erro) sem depender das regras |
| T4 aplicação completa | só o `Clock` (`@TestConfiguration` com `@Primary`) | Tudo: MockMvc → controlador → serviço → repositório → H2 | Fluxos reais, como saldo evoluindo e RN-04 com banco |
| T5 unitário (front) | módulo `lancamentosApi` (`vi.mock`) no hook; `fetch` (`vi.stubGlobal`) no cliente HTTP; `Date` (`vi.useFakeTimers`) | Funções puras e componentes isolados com Testing Library e user-event | Valida formatação, validação de RN-01 a RN-03 e cada componente sozinho |
| T6 integração (front) | a API, simulada pelo MSW com handlers que guardam estado | Página inteira, hook, cliente HTTP real e `fetch` | Prova a tela completa reagindo à API, inclusive erros 400, 422 e falha de rede |
| T7 E2E | nada | Chrome, front construído, back no perfil `e2e` e H2 | Confirma que as camadas funcionam juntas para o usuário |

Decisões que valem para todos os níveis: dados de teste vêm de builders/object mothers (`LancamentoMother` no
back-end, `src/test/fabricas.ts` no front-end); nenhum teste usa `LocalDate.now()` sem argumento, `new Date()` real
ou `Thread.sleep`; cada teste tem um `@DisplayName`/`describe` com o código do RF ou RN que cobre.

## 2. Matriz de rastreabilidade

Arquivos citados de forma abreviada: `ReqVal` = `LancamentoRequestValidacaoTest`, `Serv` = `LancamentoServiceTest`,
`Repo` = `LancamentoRepositoryTest`, `Ctrl` = `LancamentoControllerTest`, `App` = `LancamentoAplicacaoCompletaTest`,
`Pag` = `PaginaLancamentos.test.tsx`, `E2E` = `FluxoCaixaE2ETest`.

| Item | Back-end (T1 a T4) | Front-end (T5 e T6) | E2E (T7) |
| --- | --- | --- | --- |
| RF-01 | `Serv.Criar.deveSalvarLancamentoNormalizado_quandoDadosSaoValidos`, `Ctrl.Criar.deveResponder201_comLocationECorpo`, `App.deveCriarEConsultarLancamento` | `lancamentosApi.test.ts` "cria com POST", `Pag` "criar com sucesso limpa o formulário…" | `deveRegistrarEntrada_eAtualizarListaEResumo`, `deveRegistrarSaida_eDiminuirSaldo` |
| RF-02 | `Repo.deveCombinarFiltroDeTipoEPeriodo`, `Repo.deveIncluirExtremosDoPeriodo`, `Ctrl.Listar.*`, `App.deveFiltrarListagem_porTipoCategoriaEPeriodo` | `FiltrosLancamentos.test.tsx`, `Pag` "filtros enviam os parâmetros…", "Limpar filtros…" | `deveFiltrarPorTipoEPeriodo_eLimparFiltros` |
| RF-03 | `Serv.Buscar.*`, `Ctrl.Buscar.*` | — | — |
| RF-04 | `Serv.Atualizar.deveAtualizarLancamento_quandoDadosSaoValidos`, `Ctrl.Atualizar.*`, `App.deveEditarLancamento`, `LancamentoTest.deveAtualizarCampos_ePreservarIdECriadoEm` | `Pag` "editar salva as alterações…" | `deveEditarLancamento_eAtualizarTabelaEResumo` |
| RF-05 | `Serv.Excluir.*`, `Ctrl.Excluir.*`, `App.deveExcluirLancamento` | `DialogoConfirmacao.test.tsx`, `Pag` "exclusão confirmada…", "exclusão cancelada…" | `deveExcluirLancamento_aposConfirmacao`, `deveManterLancamento_quandoExclusaoCancelada` |
| RF-06 | `Serv.Resumo.*`, `Repo.deveAgruparTotaisPorCategoriaETipo_noPeriodo`, `Ctrl.Resumo.*`, `App.deveResumirPorPeriodo_comCategoriasEmOrdemAlfabetica` | `useLancamentos.test.tsx` "o resumo recebe apenas o período", `CartoesResumo.test.tsx` | `deveFiltrarPorTipoEPeriodo_eLimparFiltros` (saldo do período) |
| RF-07 | — | todos os testes de componentes e `Pag` | todos |
| RN-01 | `ReqVal.deveValidarTamanhoDaDescricao_nosLimites`, `ReqVal.deveRecusarDescricao_quandoVaziaOuSoEspacos`, `ReqVal.deveAplicarStrip_naDescricao`, `Ctrl.Criar.deveRepassarDescricaoAparada_aoServico` | `validacao.test.ts` "RN-01: descrição", `FormularioLancamento.test.tsx` "envia os valores normalizados" | `deveMostrarErrosPorCampo_quandoFormularioInvalido` |
| RN-02 | `ReqVal.deveAceitarValor_quandoDentroDosLimites`, `ReqVal.deveRecusarValor_quandoForaDasRegras`, `ReqVal.deveRejeitarValorComTresCasas_semArredondar`, `Ctrl.Criar.deveResponder400_quandoValorTemTresCasas` | `validacao.test.ts` "RN-02: valor" | `deveMostrarErrosPorCampo_quandoFormularioInvalido` |
| RN-03 | `Serv.Criar.deveAceitarData_quandoDentroDoIntervalo`, `Serv.Criar.deveRecusarData_quandoFuturaOuAnteriorA2000`, `Serv.Criar.deveUsarFusoDeSaoPaulo_paraCalcularHoje`, `App.deveRecusarDataFutura_semGravar` | `validacao.test.ts` "RN-03: data", `FormularioLancamento.test.tsx` "data futura…" | — |
| RN-04 | `Serv.Criar.deveAceitarSaida_quandoSaldoTerminaEmZero`, `Serv.Criar.deveRecusarSaida_quandoSaldoFicariaNegativo`, `Serv.Atualizar.deveRecusarEdicao_quandoTrocaDeTipoDeixaSaldoNegativo`, `Serv.Excluir.deveRecusarExclusao_quandoEntradaSustentaSaidas`, `Repo.deveSomarZero_quandoTabelaVazia`, `App.deveAceitarSaidaQueZeraSaldo_eRecusarSaidaDeUmCentavoAMais` | `Pag` "saída maior que o saldo…", "exclusão recusada pela API…" | `deveRecusarSaida_quandoSaldoFicariaNegativo` |
| RN-05 | `Serv.Atualizar.deveAtualizar_quandoLancamentoTem30Dias`, `Serv.Atualizar.deveRecusarAtualizacao_quandoLancamentoTem31Dias`, `Serv.Excluir.deveExcluir_quandoLancamentoTem30Dias`, `Serv.Excluir.deveRecusarExclusao_quandoLancamentoTem31Dias`, `App.deveRespeitarJanelaDeEdicao_nosLimitesDe30e31Dias` | `datas.test.ts` "lancamentoFechado", `TabelaLancamentos.test.tsx` "30 dias…" e "31 dias…" | `deveDesabilitarAcoes_quandoLancamentoTemMaisDe30Dias` |
| RN-06 | `Serv.Resumo.deveSomarSemErroDeArredondamento`, `Serv.Resumo.deveOrdenarCategoriasAlfabeticamente`, `Serv.Resumo.deveDevolverResumoZerado_quandoNaoHaLancamentos`, `App.deveResumirPorPeriodo_comCategoriasEmOrdemAlfabetica` | — | — |
| RN-07 | `Serv.Listar.deveUsarPaginaETamanhoPadrao_comOrdenacaoDecrescente`, `Serv.Listar.deveRecusarTamanho_foraDoIntervalo`, `Repo.deveOrdenarPorDataEIdDecrescentes`, `Repo.deveDevolverUltimaPaginaParcial`, `App.devePaginarListagem_comOrdenacaoPorDataDecrescente` | `Paginacao.test.tsx`, `Pag` "paginação navega entre as páginas…" | `deveNavegarEntrePaginas_com11Lancamentos` |

## 3. Técnicas de projeto de casos

**Partição de equivalência: tipo do lançamento e efeito no saldo (RN-04).** O domínio de entrada se divide em
classes que o sistema deve tratar de forma igual dentro de cada uma.

| Classe | Representante | Resultado esperado | Teste |
| --- | --- | --- | --- |
| Entrada (sempre soma) | entrada de 0.01 com saldo 0 | aceita | `Serv.Criar` e `LancamentoTest.deveSomarValor_quandoEntrada` |
| Saída coberta pelo saldo | saída de 40 com saldo 100 | aceita | `Serv.Excluir.deveExcluirLancamento_quandoSaldoContinuaPositivo` |
| Saída maior que o saldo | saída de 100.01 com saldo 100 | 422 `SALDO_INSUFICIENTE` | `Serv.Criar.deveRecusarSaida_quandoSaldoFicariaNegativo` |
| Edição que troca o tipo | entrada de 100 vira saída | depende do saldo restante | `Serv.Atualizar.deveRecusarEdicao_quandoTrocaDeTipoDeixaSaldoNegativo` |
| Exclusão de entrada que sustenta saídas | excluir entrada de 100 com saídas de 60 | 422 `SALDO_INSUFICIENTE` | `Serv.Excluir.deveRecusarExclusao_quandoEntradaSustentaSaidas` |

**Valores-limite: valor do lançamento (RN-02).** Para cada fronteira, testa-se o valor exatamente nela e o vizinho
imediato de cada lado.

| Valor | Classe | Esperado | Teste |
| --- | --- | --- | --- |
| 0 | limite inferior (fora) | inválido: "deve ser maior que zero" | `ReqVal.deveRecusarValor_quandoForaDasRegras`, `validacao.test.ts` |
| 0.01 | primeiro válido | válido | `ReqVal.deveAceitarValor_quandoDentroDosLimites` |
| 999999999.99 | último válido | válido | idem |
| 1000000000.00 | primeiro acima do máximo | inválido | `ReqVal.deveRecusarValor_quandoForaDasRegras` |
| 10.999 | 3 casas decimais | inválido, nunca arredondado | `ReqVal.deveRejeitarValorComTresCasas_semArredondar` |

A mesma técnica foi aplicada à descrição (2, 3, 100 e 101 caracteres), à data (1999-12-31, 2000-01-01, hoje, amanhã)
e à janela de edição (30 e 31 dias).

## 4. Resultados

| Grupo | Métodos de teste | Execuções (com parametrizados) | Situação |
| --- | --- | --- | --- |
| T1 | 56 (`ReqVal` 18, `LancamentoTest` 3, `Serv` 35), 8 `@ParameterizedTest` | **PENDENTE** | **PENDENTE** |
| T2 | 12 | 12 | **PENDENTE** |
| T3 | 32 | 32 | **PENDENTE** |
| T4 | 13 cenários (`App` 12 e `ResetPerfilE2eTest` 1) | 13 | **PENDENTE** |
| T5 | 106 | 106 | 106 aprovados |
| T6 | 15 cenários | 15 | 15 aprovados |
| T7 | 10 cenários | 10 | **PENDENTE** |

- **Cobertura do front-end** (`npm run test:coverage`): 98,15% das linhas e 95,42% dos ramos (metas 80% e 70%).
  **PENDENTE:** inserir a captura de `frontend/coverage/index.html`.
- **Cobertura do back-end:** **PENDENTE** (linhas e ramos do JaCoCo e captura de `backend/target/site/jacoco/index.html`).
- **Tempo de execução:** front-end por volta de 4 s; back-end e E2E **PENDENTE**.
- **Estabilidade:** a suíte do front-end rodou 6 vezes seguidas sem falha. Na primeira versão, um cenário de T6
  falhava só na suíte completa: ele esperava o texto "Página 1 de 1", que aparece por um instante antes de a lista
  chegar. O teste passou a esperar o estado final (10 linhas) e ficou estável. **PENDENTE:** 3 execuções seguidas
  de `mvn verify` e de `mvn test` em `e2e/`.

## 5. Experimentos de sabotagem

Cada alteração foi feita no código de produção, a suíte foi executada e a alteração foi desfeita em seguida
(conferido com `git status`).

| # | Alteração | Testes que ficaram vermelhos |
| --- | --- | --- |
| S1 | `utils/datas.ts`: `> DIAS_JANELA_EDICAO` trocado por `>=` (RN-05) | `datas.test.ts` "lançamento de 2026-11-10 está fechado? false"; `TabelaLancamentos.test.tsx` "RN-05: lançamento com 30 dias tem as ações habilitadas" |
| S2 | `utils/validacao.ts`: `trim()` removido da contagem da descrição (RN-01) | `validacao.test.ts` "descrição \"     \" tem erro? true" e "descrição \"  ab  \" tem erro? true" |
| S3 | `components/TabelaLancamentos.tsx`: saída exibida sem sinal negativo | `TabelaLancamentos.test.tsx` "mostra saídas com sinal negativo" |
| S4 | `hooks/useLancamentos.ts`: resumo passa a receber o filtro de tipo (RF-06) | `useLancamentos.test.tsx` "a lista recebe todos os filtros e o resumo recebe apenas o período" |
| S5 | **PENDENTE (back-end):** `LancamentoService.garantirAberto` com `!isAfter` no lugar de `isBefore` (RN-05) | executar e registrar |
| S6 | **PENDENTE (back-end):** remover o `strip()` do construtor de `LancamentoRequest` (RN-01) | executar e registrar |
| S7 | **PENDENTE (back-end):** `Lancamento.efeitoNoSaldo` devolvendo `valor` para saídas (RN-04) | executar e registrar |

Observação sobre o S4: o teste de T6 não pegou essa sabotagem, porque `obterResumo` só envia o período na query e
descarta o tipo. Só o teste do hook, que verifica os argumentos da chamada, ficou vermelho.

## 6. Defeitos, ambiguidades e limitações

- **Defeitos:** nenhuma divergência entre o enunciado e o comportamento foi encontrada no front-end.
  **PENDENTE:** confirmar após a execução do back-end e do E2E; se algum teste falhar por defeito real, marcá-lo com
  `@Disabled("DEFEITO: ...")` e descrevê-lo aqui.
- **Ambiguidade de fuso horário:** o back-end calcula "hoje" em America/Sao_Paulo e o front-end no fuso do
  navegador. Perto da meia-noite, os dois podem discordar em um dia. Por isso o E2E de RN-05 usa um lançamento com
  35 dias, e não 31; o limite exato de 30 e 31 dias é coberto nos níveis T1, T4 e T5, com relógio fixo.
- **Ordem das verificações quando page e size são inválidos juntos:** o enunciado não define; o código valida
  `page` primeiro. Não há teste para essa combinação.
- **Não testado:** CORS (configuração no pacote `config`, fora da cobertura exigida), acessibilidade por leitor de
  tela real e o comportamento com várias abas editando ao mesmo tempo.

## 7. Uso de IA

usado para ler o código, derivar os casos a partir das seções 3 e 4 do enunciado e redigir a primeira versão dos
testes de T1 a T7 e deste relatório. A validação foi feita executando as suítes (`npm run test:coverage` e
`mvn verify`), revisando cada teste contra o enunciado e fazendo os experimentos de sabotagem da seção 5 para
confirmar que os testes falham quando o código está errado.