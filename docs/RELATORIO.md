# Relatório de Testes – FluxoCaixa (Grupo XX)

> Rascunho. Os trechos marcados com **[PREENCHER]** dependem da execução na máquina do grupo
> (números de cobertura, tempos, capturas de tela e resultado das sabotagens).

Integrantes e responsabilidades:

| Integrante | Parte | Arquivos |
| --- | --- | --- |
| Integrante 1 – [NOME] | T1 (unitário back-end) e T2 (persistência) + dados de teste do back-end | `support/`, `dto/`, `domain/`, `service/`, `repository/` |
| Integrante 2 – [NOME] | T3 (camada web), T4 (aplicação completa) e T7 (E2E Selenium) | `controller/`, `integracao/`, `e2e/` |
| Integrante 3 – [NOME] | T5 (unitário front-end), T6 (integração com MSW) e consolidação do relatório | `frontend/src/**/*.test.ts(x)`, `frontend/src/test/` |

## 1. Estratégia de testes

A suíte segue a pirâmide: a maior parte das regras é verificada por testes unitários rápidos (T1 e T5), um grupo menor
de testes de integração verifica as fronteiras (banco, HTTP, página com camada HTTP) e poucos testes E2E confirmam que a
pilha inteira funciona junta.

| Nível | O que foi mockado | O que foi exercitado de verdade |
| --- | --- | --- |
| T1 – unitário back-end | `LancamentoRepository` (Mockito) e `Clock` (`Clock.fixed` em 10/12/2026, America/Sao_Paulo) | `LancamentoService`, entidade `Lancamento`, Bean Validation do `LancamentoRequest` (Validator do Jakarta, sem Spring) |
| T2 – persistência | nada | consultas do repositório (`Specification`, `@Query`, somas) no H2 com `@DataJpaTest` |
| T3 – camada web | `LancamentoService` (`@MockitoBean`) | controlador, Jackson, Bean Validation, `GlobalExceptionHandler`, CORS (`@WebMvcTest` + MockMvc) |
| T4 – aplicação completa | só o `Clock` (bean `@Primary` em `@TestConfiguration`) | controlador + serviço + repositório + H2 (`@SpringBootTest` + MockMvc); perfil `e2e` em contexto separado |
| T5 – unitário front-end | módulo `lancamentosApi` (`vi.mock`) no hook; `fetch` (`vi.stubGlobal`) nos testes da camada HTTP; `Date` (`vi.useFakeTimers({ toFake: ['Date'] })`) | funções puras, hook e cada componente isolado com Testing Library + user-event |
| T6 – integração front-end | API simulada pelo MSW com handlers que guardam estado | página inteira, hook, componentes e a camada HTTP real (`fetch`) |
| T7 – E2E | nada | Chrome real, front-end construído (`npm run preview`), back-end no perfil `e2e` e H2 |

Decisões:

- O tempo vem sempre de um relógio controlado: `Clock` injetado no back-end e `Date` falsificado no front-end. Nenhum teste
  usa `LocalDate.now()` sem argumento nem o relógio real (exceto o E2E, que calcula datas relativas com `ApiE2E.hoje()`).
- Dados de teste por *builders*/*object mothers*: `LancamentoBuilder` e `RelogioFixo` (back-end) e `src/test/fabricas.ts`
  (front-end).
- No E2E a massa de dados é criada pela API (`ApiE2E.criarLancamento`) e a tela é usada só para a ação testada. Os
  localizadores ficam em Page Objects (`PaginaPrincipalPO`, `FormularioLancamentoPO`, `DialogoConfirmacaoPO`), com
  `WebDriverWait` e sem `Thread.sleep`.

## 2. Matriz de rastreabilidade

| Req. | Testes que cobrem |
| --- | --- |
| RF-01 | `LancamentoServiceTest.Criar.*`; `LancamentoControllerWebTest.Criar.*`; `FluxoCaixaIntegracaoTest.deveExecutarCicloCompletoDeUmLancamento`; `PaginaLancamentos.test.tsx` "RF-01: criação com sucesso…"; `FormularioLancamento.test.tsx`; `FluxoCaixaE2ETest` cenários 1 e 2 |
| RF-02 | `LancamentoServiceTest.Listar.*`; `LancamentoRepositoryTest.deveAplicarTipoEPeriodoJuntos`, `deveIncluirOsExtremosDoPeriodo`, `deveFiltrarPorCategoria`; `LancamentoControllerWebTest.Listar.*`; `FluxoCaixaIntegracaoTest.deveFiltrarEPaginarSobreMassaDeDados`; `FiltrosLancamentos.test.tsx`; `PaginaLancamentos.test.tsx` "filtros enviam os parâmetros corretos…"; E2E cenário 5 |
| RF-03 | `LancamentoServiceTest.Buscar.*`; `LancamentoControllerWebTest.Buscar.*`; `FluxoCaixaIntegracaoTest.deveExecutarCicloCompletoDeUmLancamento` |
| RF-04 | `LancamentoServiceTest.Atualizar.*`; `LancamentoTest.devePreservarIdECriadoEm_quandoAtualizado`; `LancamentoControllerWebTest.Atualizar.*`; `PaginaLancamentos.test.tsx` "RF-04: edição pelo diálogo…"; E2E cenário 6 |
| RF-05 | `LancamentoServiceTest.Excluir.*`; `LancamentoControllerWebTest.Excluir.*`; `DialogoConfirmacao.test.tsx`; `PaginaLancamentos.test.tsx` "exclusão confirmada" e "exclusão cancelada"; E2E cenário 7 |
| RF-06 | `LancamentoServiceTest.Resumo.*`; `LancamentoRepositoryTest.deveAgruparTotaisPorCategoriaETipo`, `deveLimitarTotaisAoPeriodoInclusivo`; `LancamentoControllerWebTest.Resumo.*`; `FluxoCaixaIntegracaoTest.deveAtualizarSaldoAoLongoDasOperacoes`; `CartoesResumo.test.tsx` |
| RF-07 | todos os arquivos `*.test.tsx` de `components/` e `pages/`; `FluxoCaixaE2ETest` (9 cenários) |
| RN-01 | `LancamentoRequestValidacaoTest.Descricao.*`; `LancamentoServiceTest.deveSalvarDescricaoAparada`; `LancamentoControllerWebTest.Criar.deveEntregarDescricaoAparadaAoServico`; `validacao.test.ts` "RN-01: descrição"; E2E cenário 4 |
| RN-02 | `LancamentoRequestValidacaoTest.Valor.*`; `LancamentoControllerWebTest.Criar.deveResponder400_quandoValorComTresCasas`; `validacao.test.ts` "RN-02: valor"; E2E cenário 4 |
| RN-03 | `LancamentoServiceTest.Criar.deveAceitarData…`/`deveRecusarData…`, `Atualizar.deveRecusarEdicao_quandoNovaDataFutura`; `FluxoCaixaIntegracaoTest.deveValidarDataContraOClockInjetado`; `validacao.test.ts` "RN-03: data" |
| RN-04 | `LancamentoServiceTest` (saldo zero / -0.01 em criar, editar e excluir); `LancamentoTest`; `LancamentoRepositoryTest.deveSomarZero_quandoTabelaVazia`; `FluxoCaixaIntegracaoTest.deveRecusarSaida_quandoSaldoFicariaNegativo` e outros; `PaginaLancamentos.test.tsx` "RN-04: …"; E2E cenário 3 |
| RN-05 | `LancamentoServiceTest.Atualizar.devePermitirEdicao_quandoAteTrintaDias`/`deveRecusarEdicao_quandoMaisDeTrintaDias`, `Excluir.*`; `FluxoCaixaIntegracaoTest.deveAplicarJanelaDeEdicao_comClockFixo`; `datas.test.ts`; `TabelaLancamentos.test.tsx`; E2E cenário 8 |
| RN-06 | `LancamentoServiceTest.Resumo.deveListarCategoriasEmOrdemAlfabetica…`, `deveDevolverZeros…`; `FluxoCaixaIntegracaoTest.deveResumirPeriodoComCategoriasEmOrdem` |
| RN-07 | `LancamentoServiceTest.Listar.*`; `LancamentoRepositoryTest.deveOrdenarPorDataDescEIdDesc`, `deveDevolverUltimaPaginaParcial`; `FluxoCaixaIntegracaoTest.deveOrdenarPorIdDecrescente_quandoMesmaData`; `Paginacao.test.tsx`; `PaginaLancamentos.test.tsx` "RN-07: paginação…"; E2E cenário 9 |

## 3. Técnicas de projeto de casos

### Partição de equivalência – tipo de operação × efeito no saldo (RN-04)

| Partição | Representante | Resultado esperado | Teste |
| --- | --- | --- | --- |
| Entrada (sempre aumenta o saldo) | entrada de 0.01 com saldo 0 | aceita | `deveAceitarEntrada_quandoSaldoZero` |
| Saída com saldo resultante ≥ 0 | saída de 100.00 com saldo 100.00 | aceita | `deveAceitarSaida_quandoSaldoTerminaEmZero` |
| Saída com saldo resultante < 0 | saída de 100.01 com saldo 100.00 | 422 `SALDO_INSUFICIENTE` | `deveRecusarSaida_quandoSaldoFicariaNegativo` |
| Exclusão de entrada que sustenta saídas | excluir entrada 100 com saídas 60 | recusada | `deveRecusarExclusao_quandoEntradaSustentaSaidas` |
| Edição que troca ENTRADA por SAÍDA | entrada 50 vira saída 0.01 | recusada | `deveRecusarEdicao_quandoTrocaDeTipoDeixaSaldoNegativo` |

### Valores-limite – descrição (RN-01) e janela de edição (RN-05)

| Campo | Limite | Casos | Esperado |
| --- | --- | --- | --- |
| descrição (após trim) | mínimo 3 | 2 / 3 caracteres | inválida / válida |
| descrição (após trim) | máximo 100 | 100 / 101 caracteres | válida / inválida |
| descrição | vazia, só espaços | `""`, `"   "` | inválida |
| valor | > 0 | 0 / 0.01 | inválido / válido |
| valor | ≤ 999999999.99 | 999999999.99 / 1000000000.00 | válido / inválido |
| valor | 2 casas | 10.99 / 10.999 | válido / inválido (não arredonda) |
| data | ≤ hoje | hoje / amanhã | válida / inválida |
| data | ≥ 2000-01-01 | 2000-01-01 / 1999-12-31 | válida / inválida |
| idade do lançamento | ≤ 30 dias | 30 / 31 dias | editável / `LANCAMENTO_FECHADO` |

## 4. Resultados [PREENCHER]

| Grupo | Nº de testes (métodos / execuções) | Tempo |
| --- | --- | --- |
| T1 | 48 métodos, 10 `@ParameterizedTest` (execuções: ver Surefire) | |
| T2 | 10 | |
| T3 | 33 | |
| T4 | 14 cenários | |
| T5 | 92 execuções | |
| T6 | 12 cenários | |
| T7 | 9 cenários | |

Cobertura back-end (JaCoCo): linhas **[PREENCHER]%**, ramos **[PREENCHER]%** – captura de `backend/target/site/jacoco/index.html`.
Cobertura front-end (Vitest v8): linhas **97,69%**, ramos **93,46%** (medido no desenvolvimento; confirmar e anexar a captura de `frontend/coverage/index.html`).
Estabilidade: três execuções seguidas de `mvn verify`, `npm run test:coverage` e `mvn test` (e2e) sem falhas **[PREENCHER]**.

## 5. Experimentos de sabotagem [PREENCHER com o resultado real]

Cada integrante fez uma alteração, rodou a suíte, registrou o que ficou vermelho e desfez a alteração (`git restore`).

| # | Alteração no código de produção | Testes que falharam |
| --- | --- | --- |
| 1 (Integrante 1) | RN-05: em `LancamentoService.garantirAberto`, `isBefore(limite)` trocado por `!isAfter(limite)` (equivale a trocar `<` por `<=`) | esperado: `devePermitirEdicao_quandoAteTrintaDias[30]`, `devePermitirExclusao_quandoExatamenteTrintaDias`, `FluxoCaixaIntegracaoTest.deveAplicarJanelaDeEdicao_comClockFixo` |
| 2 (Integrante 2) | RN-01: remover o `strip()` do construtor de `LancamentoRequest` | esperado: `LancamentoRequestValidacaoTest` (`"   "`, `"  ab  "`, aparar), `deveSalvarDescricaoAparada`, `deveEntregarDescricaoAparadaAoServico` |
| 3 (Integrante 3) | Front-end, RN-05: em `utils/datas.ts`, trocar `> DIAS_JANELA_EDICAO` por `>=` | esperado: `datas.test.ts` (30 dias), `TabelaLancamentos.test.tsx` "com exatamente 30 dias…" |
| 4 (extra) | RN-04: em `Lancamento.efeitoNoSaldo`, inverter o sinal da saída | esperado: `LancamentoTest`, testes de saldo do `LancamentoServiceTest` e do `FluxoCaixaIntegracaoTest` |

## 6. Defeitos, ambiguidades e limitações

- **Defeitos**: nenhum teste ignorado até o momento. Se algum teste falhar por defeito real, marcar com
  `@Disabled("DEFEITO: ...")` / `it.skip` com comentário e descrever aqui. **[PREENCHER]**
- **Ambiguidade – espaços Unicode**: o front-end usa `trim()` (remove também o espaço não separável U+00A0) e o back-end
  usa `strip()` (que não remove U+00A0). Uma descrição como `" ab "` é inválida no cliente e válida na API.
- **Ambiguidade – "hoje"**: o back-end calcula "hoje" no fuso America/Sao_Paulo e o front-end no fuso do navegador; perto
  da meia-noite, em outro fuso, cliente e servidor podem discordar (RN-03 e RN-05). Os testes fixam o relógio, então esse
  risco não é coberto.
- **Ambiguidade – cabeçalho Location**: a API devolve um caminho relativo (`/api/lancamentos/{id}`); os testes aceitam
  qualquer valor terminado nesse caminho.
- **Limitações**: não há teste de acessibilidade automatizado (só localização por papel/rótulo e teclado no diálogo), nem
  de concorrência (duas exclusões simultâneas poderiam, em tese, contornar a RN-04), nem testes em outros navegadores além
  do Chrome.

## 7. Uso de IA

Usamos o Claude (Anthropic) para propor a divisão do trabalho, gerar um primeiro rascunho dos testes e deste relatório.
Validação: cada integrante leu e entendeu os testes da sua parte, rodou a suíte localmente (três vezes), conferiu a
cobertura e fez os experimentos de sabotagem para confirmar que os testes falham quando o código está errado.
**[Ajustar para descrever o que o grupo realmente fez.]**
