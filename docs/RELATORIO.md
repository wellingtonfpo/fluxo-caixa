# Relatório de Testes – FluxoCaixa (Grupo 04)

Integrantes e responsabilidades:

| Integrante | Parte | Arquivos |
| --- | --- | --- |
| Carlos Andrey Bezerra Henrique | T1 (unitário back-end) e T2 (persistência) + dados de teste do back-end | `support/`, `dto/`, `domain/`, `service/`, `repository/` |
| Maria Eduarda Machado Costa | T3 (camada web), T4 (aplicação completa) e T7 (E2E Selenium) | `controller/`, `integracao/`, `e2e/` |
| Rogeane Alves Bezerra | T5 (unitário front-end), T6 (integração com MSW) e consolidação do relatório | `frontend/src/**/*.test.ts(x)`, `frontend/src/test/` |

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

## 4. Resultados

| Grupo | Nº de testes (métodos / execuções) | Tempo |
| --- | --- | --- |
| T1 | 75 execuções (48 métodos, 10 `@ParameterizedTest`) | < 1 s |
| T2 | 10 | 0,5 s |
| T3 | 33 | 9,5 s (inclui subir o contexto web) |
| T4 | 13 cenários (12 no perfil padrão + 1 no perfil `e2e`) | 8,1 s |
| T5 | 92 execuções | 11,2 s para T5 + T6 juntos (`npx vitest run --coverage`, 12 arquivos, 104 testes) |
| T6 | 12 cenários | (incluído acima) |
| T7 | 9 cenários (todos os 9 do enunciado) | 14,7 s (43 s com a compilação do Maven) |

E2E: `mvn test` em `e2e/` (Chrome, back-end no perfil `e2e`, front-end via `npm run preview`) – 9 testes, 0 falhas, `BUILD SUCCESS`.
Back-end: `mvn clean verify` com JDK 21 – 131 testes, 0 falhas, 0 ignorados, `BUILD SUCCESS` em 34 s.
Cobertura back-end (JaCoCo): linhas **100%**, ramos **95,7%** (metas: 85% e 75%) – captura de `backend/target/site/jacoco/index.html`:

![Cobertura do back-end (JaCoCo)](cobertura-backend.png)

Cobertura front-end (Vitest v8): linhas **97,69%**, ramos **93,46%** (metas: 80% e 70%) – captura de `frontend/coverage/index.html`:

![Cobertura do front-end (Vitest)](cobertura-frontend.png)

Estabilidade: `mvn verify` (back-end) e `npm run test:coverage` (front-end) executados 3 vezes seguidas, sempre com
131/131 e 104/104 testes aprovados e a mesma cobertura (nenhuma falha intermitente). E2E: `mvn test` em `e2e/` executado 3 vezes seguidas, sempre
9/9 cenários aprovados.

## 5. Experimentos de sabotagem

Cada alteração foi feita no código de produção, a suíte foi executada e a alteração foi desfeita em seguida
(`git checkout -- <arquivo>`); nenhuma delas foi entregue. Em todas, pelo menos um teste ficou vermelho.

| # | Alteração no código de produção | Resultado | Testes que falharam |
| --- | --- | --- | --- |
| 1 | RN-05: em `LancamentoService.garantirAberto`, `lancamento.getData().isBefore(limite)` trocado por `!lancamento.getData().isAfter(limite)` (equivale a trocar `<` por `<=`) | 131 testes, 1 falha e 2 erros | `LancamentoServiceTest$Atualizar.devePermitirEdicao_quandoAteTrintaDias` (caso de 30 dias); `LancamentoServiceTest$Excluir.devePermitirExclusao_quandoExatamenteTrintaDias`; `FluxoCaixaIntegracaoTest.deveAplicarJanelaDeEdicao_comClockFixo` |
| 2 | RN-01: no construtor de `LancamentoRequest`, `descricao.strip()` removido (a descrição deixa de ser aparada) | 131 testes, 7 falhas | `LancamentoRequestValidacaoTest$Descricao`: `deveRecusarDescricao_quandoVaziaSoEspacosOuCurta` (casos `"   "` e `"  ab  "`), `deveApararDescricao_noConstrutorDoRecord`, `deveAceitarDescricao_quando100CaracteresMaisEspacosNasPontas`; `LancamentoServiceTest$Criar.deveSalvarLancamento_comDadosNormalizadosECriadoEmDoClock`; `LancamentoServiceTest.deveSalvarDescricaoAparada`; `LancamentoControllerWebTest$Criar.deveEntregarDescricaoAparadaAoServico` |
| 3 | RN-05 no front-end: em `utils/datas.ts`, `> DIAS_JANELA_EDICAO` trocado por `>= DIAS_JANELA_EDICAO` | 104 testes, 3 falhas | `datas.test.ts` "lançamento de 2026-11-10 (30 dias) -> fechado = false" e "usa a data de hoje do navegador…"; `TabelaLancamentos.test.tsx` "RN-05: com exatamente 30 dias as ações continuam habilitadas…" |

Conclusão: as três mutações nos limites e na normalização foram detectadas por testes unitários e também por testes
de integração, o que indica que os casos de valor-limite (30/31 dias, descrição com espaços) estão de fato verificados.

## 6. Defeitos, ambiguidades e limitações

- **Defeitos**: nenhum defeito real foi encontrado; nenhum teste está ignorado (`@Disabled`/`it.skip`). Os 131 testes do
  back-end e os 104 do front-end passam.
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

Ferramenta: Claude (Anthropic).

Para que foi usado:

- leitura do enunciado e do código e proposta de divisão do trabalho entre os três integrantes;
- geração da primeira versão de todos os testes (T1 a T7), dos *builders*/*object mothers*, dos Page Objects e do
  rascunho deste relatório;
- correção de um erro de compilação encontrado na primeira execução (`verify(...).delete(any())` ambíguo no
  `LancamentoServiceTest`) e diagnóstico de uma falha de ambiente (o Maven estava usando o JDK 25, incompatível com o
  Mockito/Byte Buddy do projeto; a suíte passou a rodar com o JDK 21 exigido pelo enunciado).

Como validamos o que foi gerado:

- executamos toda a suíte nas nossas máquinas, três vezes seguidas (back-end, front-end e E2E), sem falhas;
- conferimos a cobertura nos relatórios do JaCoCo e do Vitest;
- fizemos os três experimentos de sabotagem da seção 5 para comprovar que os testes falham quando o código de produção
  está errado;
- conferimos que nenhum arquivo de produção foi alterado (`git status` limpo após cada experimento).
