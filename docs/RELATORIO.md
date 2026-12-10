# Relatório de Testes — FluxoCaixa (Grupo 05)

**Equipe:** Davy, Kauan e Emanuel · **Disciplina:** Testes e Qualidade de Software (ADS) · **Branch:** `grupo05`

> Este arquivo reúne a parte do **Emanuel** (front-end: T5 e T6). As seções 1, 4 (back-end e E2E) e 7 são de Davy e as evidências de JaCoCo/E2E são de Kauan; ficam marcadas como pendentes.

## 1. Estratégia de testes

*(Pendente — Davy.)*

Parte do front-end (Emanuel): a pilha é Vitest 5, Testing Library e userEvent, com jsdom. Foram dois níveis:

- **T5, unitários (126 casos):** cada módulo isolado. `utils/*` sem mocks; `api/lancamentosApi` com `fetch` substituído por `vi.stubGlobal`; `useLancamentos` com o módulo da API mockado (`vi.mock`); componentes renderizados sozinhos, com callbacks `vi.fn()`. Elementos localizados por role e label, nunca por classe CSS.
- **T6, integração (12 cenários):** a `PaginaLancamentos` completa, sem mocks de módulo. A única fronteira simulada é a rede: o MSW intercepta o `fetch` real com handlers **stateful** (`src/test/handlers.ts`), que guardam os lançamentos em memória, filtram, ordenam por data DESC e id DESC, paginam e recalculam o resumo. Assim a página, o hook, o cliente HTTP e os formulários são exercitados de verdade.
- **Relógio:** `vi.useFakeTimers({ toFake: ['Date'] })` apenas em T5, para fixar RN-03/RN-05 sem travar o `userEvent`. Em T6 as datas são relativas a hoje (`diasAtras(n)`), todas dentro da janela de 30 dias.
- **Moeda:** `Intl.NumberFormat('pt-BR')` usa espaço não separável (U+00A0); `normalizarEspacos()` nos builders resolve isso, e um teste afirma o U+00A0 explicitamente.

Infraestrutura criada: `src/test/builders.ts` (fábricas `umLancamento`, `umaPagina`, `umResumo`, `valoresValidos`, `diasAtras`, `normalizarEspacos`), `src/test/handlers.ts` e `src/test/mswServer.ts`.

## 2. Matriz de rastreabilidade (parte do front-end)

Arquivos de teste em `frontend/src/`. A coluna "Back-end/E2E" fica para Davy e Kauan.

| Requisito | Testes do front-end (arquivo › título) | Back-end/E2E |
|---|---|---|
| RF-01 Registrar | `pages/PaginaLancamentos.test.tsx` › cria um lançamento: atualiza tabela e resumo…; mostra junto aos campos os erros 400 VALIDACAO…; exibe o 422 SALDO_INSUFICIENTE…<br>`components/FormularioLancamento.test.tsx` › normaliza os dados no envio…; bloqueia o envio e mostra um erro por campo…<br>`api/lancamentosApi.test.ts` › criarLancamento usa POST com o corpo em JSON | *(Davy/Kauan)* |
| RF-02 Listar/filtrar/paginar | `pages/PaginaLancamentos.test.tsx` › aplica filtros nas requisições…; navega entre páginas pedindo page=1&size=10…<br>`components/FiltrosLancamentos.test.tsx` (7 casos); `components/Paginacao.test.tsx` (6 casos); `components/TabelaLancamentos.test.tsx` (7 casos)<br>`api/lancamentosApi.test.ts` › montarQuery…; listarLancamentos envia filtros, página e tamanho | |
| RF-03 Consultar por id | Não há tela de consulta por id: **não aplicável ao front-end** (coberto só no back-end) | |
| RF-04 Editar | `pages/PaginaLancamentos.test.tsx` › edita pelo diálogo modal e atualiza tabela e cartões de resumo<br>`components/FormularioLancamento.test.tsx` › modo edição: parte dos valores iniciais e oferece Cancelar<br>`api/lancamentosApi.test.ts` › atualizarLancamento usa PUT… | |
| RF-05 Excluir | `pages/PaginaLancamentos.test.tsx` › exclui após confirmar e volta à página anterior…; não exclui quando o usuário cancela…; mostra em mensagem-erro-acao o 422…<br>`components/DialogoConfirmacao.test.tsx` (7 casos)<br>`api/lancamentosApi.test.ts` › excluirLancamento trata 204… | |
| RF-06 Resumo | `components/CartoesResumo.test.tsx` (5 casos)<br>`hooks/useLancamentos.test.ts` › envia todos os filtros à listagem, mas só o período ao resumo<br>`pages/PaginaLancamentos.test.tsx` › mostra o estado de carregamento e depois a lista e os cartões…; cenário de filtros (resumo só com dataInicio/dataFim) | |
| RF-07 Interface web | Todo o T5 de componentes e o T6 inteiro | E2E (Kauan) |
| RN-01 Trim da descrição | `utils/validacao.test.ts` › descrição (RN-01): 2/3/100/101 caracteres, espaços nas pontas, vazia e só espaços; `paraEntrada` apara a descrição<br>`components/FormularioLancamento.test.tsx` › normaliza os dados no envio | |
| RN-02 Valor | `utils/validacao.test.ts` › converterValor (vírgula, ponto, 3 casas, milhar) e valor (RN-02): 0, 0,00, -0,01, 0,01, 999999999.99, 1000000000.00, 10,999<br>`components/FormularioLancamento.test.tsx` › recusa valor com 3 casas decimais | |
| RN-03 Data | `utils/validacao.test.ts` › data (RN-03): hoje aceita, amanhã recusada, 2000-01-01 aceita, 1999-12-31 recusada | |
| RN-04 Saldo ≥ 0 | O front só **exibe** o erro 422 devolvido pela API: `pages/PaginaLancamentos.test.tsx` › exibe o 422 SALDO_INSUFICIENTE no alerta do formulário…; › mostra em mensagem-erro-acao o 422 devolvido ao excluir<br>`components/FormularioLancamento.test.tsx` › exibe a mensagem de uma ApiError sem erros por campo… | Regra em si: Davy/Kauan |
| RN-05 Janela de 30 dias | `utils/datas.test.ts` › lancamentoFechado: 29, 30 (permitido) e 31 dias (fechado), hoje<br>`components/TabelaLancamentos.test.tsx` › habilita as ações até 30 dias…; desabilita as ações, com title explicativo, acima de 30 dias | |
| RN-06 Resumo por categoria | A UI não lista categorias: o handler MSW calcula `porCategoria` em ordem alfabética, mas a regra é verificada só no back-end | Davy/Kauan |
| RN-07 Ordenação e paginação | O front não ordena; confia na API. `pages/PaginaLancamentos.test.tsx` › navega entre páginas… (page/size) e retorno automático à página anterior | Regra em si: Davy/Kauan |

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

**Descrição (RN-01, após `trim`)**

| Entrada | Tamanho | Esperado |
|---|---|---|
| `aa` | 2 | erro (abaixo do mínimo) |
| `aaa` | 3 | válida (limite inferior) |
| `a` × 100 | 100 | válida (limite superior) |
| `a` × 101 | 101 | erro (acima do máximo) |
| `  ab  ` | 2 após trim | erro |
| `  abc  ` | 3 após trim | válida |
| vazia / só espaços | 0 | erro |

**Valor (RN-02)**

| Entrada | Esperado |
|---|---|
| `-0,01` | erro: maior que zero |
| `0` / `0,00` | erro: maior que zero |
| `0,01` | válido (menor valor aceito) |
| `999999999.99` | válido (maior valor aceito) |
| `1000000000.00` | erro: acima do máximo |
| `10,999` | erro: 3 casas (nunca arredonda) |

**Data (RN-03) e janela de edição (RN-05)**, com "hoje" fixado em 2026-12-09

| Caso | Entrada | Esperado |
|---|---|---|
| RN-03 | 2026-12-09 (hoje) | válida |
| RN-03 | 2026-12-10 (amanhã) | erro: não pode ser futura |
| RN-03 | 2000-01-01 | válida |
| RN-03 | 1999-12-31 | erro: anterior a 2000-01-01 |
| RN-05 | 2026-11-10 (29 dias) | aberto |
| RN-05 | 2026-11-09 (30 dias) | aberto (limite) |
| RN-05 | 2026-11-08 (31 dias) | fechado: ações desabilitadas |

## 4. Resultados (front-end)

Comando: `cd frontend && npm run test:coverage` (Vitest 5.1.2, cobertura v8). Três execuções seguidas, todas verdes, sem testes ignorados.

| Medida | Resultado | Meta |
|---|---|---|
| Arquivos de teste | 12 passaram (12) | — |
| Testes | 138 passaram (138): T5 = 126, T6 = 12 | ≥ 35 (meta ~41) |
| Cobertura de linhas | 97,69% | ≥ 80% |
| Cobertura de ramos | 95,42% | ≥ 70% |
| Tempo da suíte | ≈ 10 s | — |
| Typecheck e build | `tsc --noEmit` e `npm run build` sem erros | — |

Testes por arquivo: `validacao` 41, `datas` 14, `FormularioLancamento` 12, `PaginaLancamentos` (T6) 12, `lancamentosApi` 11, `formatacao` 10, `DialogoConfirmacao` 7, `FiltrosLancamentos` 7, `TabelaLancamentos` 7, `useLancamentos` 6, `Paginacao` 6, `CartoesResumo` 5. Muitos casos vêm de `it.each` (cada linha da tabela conta como um teste).

> **Print do Vitest:** a captura de tela do terminal (`npm run test:coverage`) deve ser inserida aqui, em `img/vitest-terminal.png`, tirada na máquina do Emanuel.

Resumo impresso pelo Vitest no terminal ao final de `npm run test:coverage`:

```text
 Test Files  12 passed (12)
      Tests  138 passed (138)
   Duration  10.41s

Statements   : 97.34% ( 220/226 )
Branches     : 95.42% ( 146/153 )
Functions    : 95.94% ( 71/74 )
Lines        : 97.69% ( 212/217 )
```

Linhas sem cobertura: `App.tsx` (montagem simples da raiz, 4 linhas), `FormularioLancamento.tsx` linha 70, `PaginaLancamentos.tsx` linhas 52 e 63 e pequenos ramos de `useLancamentos.ts` e `Tabela`/`Filtros`.

*(Back-end/JaCoCo e E2E: Davy e Kauan.)*
### Resultados — Back-end (T3 e T4) e E2E (T7) (Kauan)

Comandos: `cd backend && mvn verify` (JaCoCo) e `cd e2e && mvn test` (Selenium WebDriver com back-end no perfil `e2e` e front-end em `preview`).

| Medida | Resultado | Meta |
|---|---|---|
| T3 — WebMvc (`LancamentoControllerWebMvcTest`) | 21 testes aprovados | ≥ 15 (meta 18) |
| T4 — Integração (`@SpringBootTest`) | 11 cenários aprovados | ≥ 10 (meta 11) |
| T7 — E2E Selenium (`FluxoCaixaE2ETest`) | 9 cenários aprovados | ≥ 8 (meta 9) |
| Cobertura de linhas (Back-end / JaCoCo) | 99,5% (192/193) | ≥ 85% |
| Cobertura de ramos (Back-end / JaCoCo) | 95% (45/47) | ≥ 75% |
| Cobertura de instruções / métodos / classes | 99% / 100% / 100% | — |

> **Print do JaCoCo:** `img/jacoco-backend.png` (relatório gerado em `backend/target/site/jacoco/index.html`).
> <img width="1096" height="294" alt="PRINT FLUXO CAIXA" src="https://github.com/user-attachments/assets/5ebba2f4-0675-4235-8bf9-58b2295f7173" />

## 5. Experimentos de sabotagem (Emanuel)

Mutação aplicada em `frontend/src` (código de produção), teste executado e alteração desfeita com `git checkout`.

| # | Alteração | Testes que ficaram vermelhos |
|---|---|---|
| 1 | `utils/datas.ts`: `> DIAS_JANELA_EDICAO` → `>= DIAS_JANELA_EDICAO` em `lancamentoFechado` (RN-05) | 3 falhas: `TabelaLancamentos` › habilita as ações para lançamentos de até 30 dias (fronteira RN-05); `datas` › exatamente 30 dias atrás ainda é permitido (fronteira); `datas` › usa hojeIso() como padrão quando o relógio é fixado |
| 2 | `utils/validacao.ts`: regex de `converterValor` passa de `\d{1,2}` para `\d+` (remove a checagem de 2 casas, RN-02) | 5 falhas: `converterValor` › rejeita "10,999" e "10.001"; `validarFormulario` › recusa "10,999" e "0.001" (formato inválido); `FormularioLancamento` › recusa valor com 3 casas decimais |

Os dois experimentos foram detectados por testes unitários (T5). Ambas as mutações foram desfeitas e a suíte voltou a 138 testes verdes.

### Experimento de sabotagem (Kauan)

Mutação aplicada em `backend/src/main/java/br/edu/ads/fluxocaixa/service/LancamentoService.java`, testes executados e alteração revertida em seguida.

| # | Alteração | Resultado durante a sabotagem |
|---|---|---|
| 3 | `LancamentoService.garantirAberto`: `lancamento.getData().isBefore(limite)` → `lancamento.getData().isAfter(limite)` (RN-05) | 1 falha em 2 testes executados (30 dias passou; 31 dias falhou). O teste esperava `LancamentoFechadoException`, mas a execução seguiu indevidamente até `LancamentoService.saldoAtual()`, lançando `NullPointerException` (`Cannot invoke "BigDecimal.subtract(BigDecimal)"`). |

Após restaurar `lancamento.getData().isBefore(limite)`, os dois testes voltaram a passar (2 executados, 0 falhas, 0 erros — `BUILD SUCCESS`), mantendo `LancamentoService.java` inalterado.

## 6. Defeitos, ambiguidades e limitações (front-end)

- **Nenhuma divergência** entre enunciado e comportamento real foi encontrada no front-end, então não há teste `it.skip`.
- **Ambiguidade:** a validação do cliente rejeita separador de milhar (`1.234,56`), conforme o código; o enunciado só exige "até 2 casas". Documentado em `validacao.test.ts`.
- **RF-03 e RN-06 não aparecem na UI** (não há consulta por id nem lista por categoria), portanto não têm teste de front-end; o risco é baixo porque estão cobertos no back-end.
- **RN-04 e RN-07** são regras do servidor: o front só exibe o 422 e confia na ordenação da API. Um erro nelas só seria detectado por T3/T4/T7.
- **Respostas fora de ordem:** os handlers MSW atendem requisições em paralelo e a ordem de chegada não é a de envio. Os testes de filtros procuram a requisição com todos os filtros em vez de olhar a última.
- **MSW 3:** a opção para falhar em requisições sem handler é `onUnhandledFrame` (e não `onUnhandledRequest`, de versões antigas). Com o nome antigo, o `tsc` falhava.
- **Não testado:** acessibilidade além de roles/labels, estilos (CSS desligado no Vitest) e comportamento em navegadores reais (coberto pelos E2E do Kauan).
- **Back-end — Precedência do `@Valid` no `PUT /api/lancamentos/{id}` (Kauan):** no `LancamentoController`, o Bean Validation roda antes de `LancamentoService.atualizar`. Por isso, um `PUT` com corpo inválido para um `id` inexistente retorna `400 VALIDACAO` antes da checagem de `404 NAO_ENCONTRADO` do serviço. A ordem de precedência do serviço (`404 → RN-05 → RN-03 → RN-04`) vale após a validação do corpo.

## 7. Uso de IA

Claude foi usado como ferramenta de apoio nos testes e o resultado foi validado rodando a suíte e que os erros encontrados foram corrigidos.
