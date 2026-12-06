# Desafio Técnico Final – Controle de Fluxo de Caixa

Disciplina: Testes e Qualidade de Software · ADS · Dec 6, 2026 · @Wellington Menezes

## 1. Contexto e objetivo

Você recebe pronta a aplicação **FluxoCaixa**, um sistema web para registrar entradas e saídas de dinheiro e acompanhar o saldo, e deve provar com testes automatizados que ela funciona. Você não escreve a aplicação: **seu trabalho é escrever somente os testes**, e a nota depende da qualidade deles.

A aplicação é pequena de propósito: um único recurso (o lançamento), poucas regras de negócio e uma tela principal. Isso concentra o seu tempo no que a disciplina avalia:

- **Testes unitários** no back-end (Java) e no front-end (React), com isolamento e dublês de teste.
- **Testes de integração** da persistência, da camada web, da aplicação Spring completa e da tela React com a API simulada.
- **Testes E2E** com Selenium WebDriver, que exercitam navegador, front-end, back-end e banco de dados juntos.

O código completo (back-end Spring Boot, front-end React e a infraestrutura pronta do Selenium) está no repositório do desafio, com um README que traz os comandos de execução. Leia o código para entender o que testar, mas não o altere (seção 2).

Ao final, você deve ser capaz de:

1. derivar casos de teste por partição de equivalência e análise de valores-limite;
2. decidir o que deve ser mockado e o que deve ser exercitado de verdade em cada nível da pirâmide de testes;
3. escrever testes determinísticos, independentes e legíveis, que falham quando o código está errado;
4. medir cobertura, sabendo que cobertura alta não prova qualidade;
5. documentar a estratégia de testes e a rastreabilidade entre requisitos e testes.

## 2. Regras gerais

| Item | Definição |
| --- | --- |
| Aplicação | back-end, front-end e infraestrutura do E2E. Você escreve apenas testes |
| Back-end | Java 21, Spring Boot 3.4, Maven, Spring Data JPA, Bean Validation, H2 em memória |
| Front-end | React 19, TypeScript, Vite |
| Testes do back-end | JUnit 5, Mockito, AssertJ, MockMvc e JaCoCo, já presentes nas dependências |
| Testes do front-end | Vitest, React Testing Library, user-event e MSW (Mock Service Worker), já instalados |
| Testes E2E | Selenium WebDriver 4 com JUnit 5 e Google Chrome |
| Versionamento | Git com histórico de commits frequentes; o histórico faz parte da avaliação |

Regras do jogo:

- **Não altere o código de produção (branch main).** Crie uma branch nova e siga com a escrita de todos os testes.
- A branch deve ter o nome com a identificação do seu grupo, por ex.: se o grupo é o 1 a branch deve ter o nome: grupo01
- O comportamento descrito nas seções 3 e 4 é a especificação. Derive os casos de teste dela e use o código para entender como chegar lá, não o contrário.
- O uso de assistentes de IA é permitido desde que declarado no relatório (seção 7).&#32;
- Cópia entre equipes ou de repositórios públicos resulta em nota zero para todos os envolvidos.

## 3. Requisitos funcionais e regras de negócio

A aplicação gerencia **lançamentos**: cada um é uma entrada (dinheiro que entra) ou uma saída (dinheiro que sai) em uma data, com valor e categoria.

### Modelo do lançamento

| Campo | Tipo | Regra |
| --- | --- | --- |
| id | Long | Gerado pelo servidor |
| descricao | String | Obrigatória; 3 a 100 caracteres após remover espaços nas pontas |
| valor | BigDecimal | Maior que 0, no máximo 999.999.999,99 e no máximo 2 casas decimais |
| tipo | Enum | `ENTRADA` ou `SAIDA` |
| categoria | Enum | `SALARIO`, `VENDAS`, `ALIMENTACAO`, `MORADIA`, `TRANSPORTE`, `LAZER`, `SAUDE`, `OUTROS` |
| data | LocalDate | Obrigatória; não pode ser futura; não pode ser anterior a 2000-01-01 |
| criadoEm | Instant | Gerado pelo servidor |

### Requisitos funcionais

| Código | Requisito |
| --- | --- |
| RF-01 | Registrar um lançamento de entrada ou de saída |
| RF-02 | Listar lançamentos com paginação e filtros opcionais por tipo, categoria e período (data inicial e final, inclusive) |
| RF-03 | Consultar um lançamento pelo id |
| RF-04 | Editar um lançamento existente |
| RF-05 | Excluir um lançamento existente |
| RF-06 | Obter o resumo financeiro (total de entradas, total de saídas, saldo e totais por categoria), opcionalmente filtrado por período |
| RF-07 | Oferecer uma interface web que cubra RF-01 a RF-06 (detalhada abaixo) |

### Regras de negócio

| Código | Regra |
| --- | --- |
| RN-01 | A descrição é aparada (trim) antes de validar e de salvar. Descrição vazia ou só com espaços é inválida. |
| RN-02 | O valor deve ser positivo e ter no máximo 2 casas decimais. Valores como 10.999 são rejeitados, nunca arredondados. |
| RN-03 | A data não pode ser posterior ao dia de hoje. "Hoje" é calculado a partir de um `Clock` injetado, no fuso `America/Sao_Paulo`. |
| RN-04 | O saldo total (soma das entradas menos soma das saídas de todos os lançamentos) nunca pode ficar negativo. Criar, editar ou excluir um lançamento que deixaria o saldo negativo é recusado com erro `SALDO_INSUFICIENTE`. |
| RN-05 | Só é possível editar ou excluir um lançamento cuja data seja de no máximo 30 dias atrás (30 dias exatos é permitido; 31 não). Caso contrário, o erro é `LANCAMENTO_FECHADO`. A regra vale para o lançamento já existente; a nova data informada numa edição só precisa respeitar RN-03. |
| RN-06 | O resumo por categoria lista apenas categorias com movimento, em ordem alfabética, cada uma com seu total de entradas e de saídas. |
| RN-07 | A listagem é ordenada por data decrescente e, em caso de empate, por id decrescente. Tamanho de página padrão 10, máximo 50. |

Ordem das verificações: em `POST`, validação do corpo (400), data (RN-03) e saldo (RN-04). Em `PUT` e `DELETE`, existência do id (404), janela de edição (RN-05), data (RN-03, só no `PUT`) e saldo (RN-04). Quando duas regras são violadas ao mesmo tempo, vale a primeira da lista.

Se o comportamento do sistema divergir deste enunciado, ou o enunciado for ambíguo, escreva o teste conforme o comportamento esperado e não corrija o código. Se o teste falhar por causa de um defeito real, mantenha-o no repositório marcado como ignorado com a justificativa (`@Disabled("DEFEITO: ...")` ou `it.skip` com comentário) e descreva o defeito no relatório. Essa é a única exceção à regra de não ter testes ignorados.

### Interface web (RF-07)

- **Cartões de resumo** com total de entradas, total de saídas e saldo, formatados em reais (R$ 1.234,56). Saldo negativo no período aparece em destaque de erro.
- **Formulário de novo lançamento** com descrição, valor, tipo, categoria e data. Validação no cliente com as mesmas regras de RN-01 a RN-03, mensagens de erro junto a cada campo e botão de envio desabilitado enquanto a requisição está em andamento. Em caso de sucesso, o formulário é limpo, e a lista e o resumo são atualizados.
- **Tabela de lançamentos** com data (dd/MM/yyyy), descrição, categoria, tipo, valor e ações. Saídas aparecem com sinal negativo. Os botões Editar e Excluir ficam desabilitados, com explicação acessível, quando o lançamento está fechado (RN-05).
- **Filtros** por tipo, categoria e período, com botão "Limpar filtros". A lista respeita todos os filtros; o resumo respeita apenas o período.
- **Paginação** com botões Anterior e Próxima e o texto "Página X de Y".
- **Estados da tela**: carregando (`role="status"`), lista vazia ("Nenhum lançamento encontrado.") e erro de comunicação (`role="alert"` com botão "Tentar novamente").
- **Exclusão** só após confirmação em diálogo (`role="dialog"`). Erros devolvidos pela API (por exemplo, `SALDO_INSUFICIENTE`) são exibidos ao usuário com a mensagem recebida.
- **Acessibilidade mínima**: todo campo tem `label` associado, a interface é operável pelo teclado e os testes localizam elementos por papel (role) e rótulo, usando `data-testid` apenas quando não houver alternativa.

## 4. Contrato da API REST

A API usa JSON em UTF-8, prefixo `/api`, nomes de campos em português exatamente como abaixo e CORS liberado para `http://localhost:5173`. O servidor sobe na porta 8080.

A API já está implementada em `backend/`. Este contrato é a especificação contra a qual você escreve os testes de integração e E2E.

| Método e rota | Sucesso | Erros possíveis | Requisito |
| --- | --- | --- | --- |
| `POST /api/lancamentos` | 201 com o lançamento e cabeçalho `Location` | 400, 422 (`SALDO_INSUFICIENTE`) | RF-01 |
| `GET /api/lancamentos` | 200 com página de lançamentos | 400 | RF-02 |
| `GET /api/lancamentos/{id}` | 200 com o lançamento | 404 | RF-03 |
| `PUT /api/lancamentos/{id}` | 200 com o lançamento atualizado | 400, 404, 422 (`SALDO_INSUFICIENTE`, `LANCAMENTO_FECHADO`) | RF-04 |
| `DELETE /api/lancamentos/{id}` | 204 sem corpo | 404, 422 (`SALDO_INSUFICIENTE`, `LANCAMENTO_FECHADO`) | RF-05 |
| `GET /api/lancamentos/resumo` | 200 com o resumo | 400 | RF-06 |
| `POST /api/test/reset` | 204; apaga todos os lançamentos | não existe (404) fora do perfil `e2e` | Apoio aos testes E2E |

Filtros de `GET /api/lancamentos` e `GET /api/lancamentos/resumo`: `tipo`, `categoria`, `dataInicio` e `dataFim` (formato `yyyy-MM-dd`, ambos inclusivos). A listagem aceita ainda `page` (começa em 0) e `size`. O resumo ignora `page`, `size`, `tipo` e `categoria` e aceita somente o período; sem período, considera todos os lançamentos.

### Exemplos

Corpo de `POST` e `PUT`:

```json
{
  "descricao": "Salário de dezembro",
  "valor": 3500.00,
  "tipo": "ENTRADA",
  "categoria": "SALARIO",
  "data": "2026-12-05"
}
```

Resposta de um lançamento (`201`, `200`):

```json
{
  "id": 1,
  "descricao": "Salário de dezembro",
  "valor": 3500.00,
  "tipo": "ENTRADA",
  "categoria": "SALARIO",
  "data": "2026-12-05",
  "criadoEm": "2026-12-06T17:40:12Z"
}
```

Resposta de `GET /api/lancamentos?page=0&size=10`:

```json
{
  "conteudo": [ { "id": 1, "descricao": "Salário de dezembro", "valor": 3500.00, "tipo": "ENTRADA", "categoria": "SALARIO", "data": "2026-12-05", "criadoEm": "2026-12-06T17:40:12Z" } ],
  "pagina": 0,
  "tamanho": 10,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

Resposta de `GET /api/lancamentos/resumo`:

```json
{
  "totalEntradas": 3500.00,
  "totalSaidas": 1200.50,
  "saldo": 2299.50,
  "porCategoria": [
    { "categoria": "MORADIA", "totalEntradas": 0.00, "totalSaidas": 1200.50 },
    { "categoria": "SALARIO", "totalEntradas": 3500.00, "totalSaidas": 0.00 }
  ]
}
```

### Formato de erro

Todo erro devolve o mesmo corpo. O campo `erros` só vem preenchido em erros de validação de campos.

```json
{
  "status": 400,
  "codigo": "VALIDACAO",
  "mensagem": "Dados inválidos.",
  "erros": [
    { "campo": "descricao", "mensagem": "deve ter entre 3 e 100 caracteres" },
    { "campo": "valor", "mensagem": "deve ser maior que zero" }
  ]
}
```

| Status | `codigo` | Quando ocorre |
| --- | --- | --- |
| 400 | `VALIDACAO` | Falha de Bean Validation no corpo (campo ausente, descrição fora de 3 a 100 caracteres, valor menor ou igual a zero, acima do máximo ou com mais de 2 casas) e data inválida pela RN-03 |
| 400 | `REQUISICAO_INVALIDA` | JSON malformado, enum desconhecido, parâmetro com formato inválido, `dataInicio` posterior a `dataFim`, `page` negativo, `size` fora de 1 a 50 |
| 404 | `NAO_ENCONTRADO` | Id inexistente ou rota inexistente |
| 405 | `METODO_NAO_PERMITIDO` | Método HTTP não suportado pela rota |
| 415 | `MIDIA_NAO_SUPORTADA` | Corpo enviado sem `Content-Type: application/json` |
| 422 | `SALDO_INSUFICIENTE` | RN-04 |
| 422 | `LANCAMENTO_FECHADO` | RN-05 |
| 500 | `ERRO_INTERNO` | Falha inesperada, sem vazar stack trace nem mensagem de exceção |

## 5. Requisitos de testes

Sua suíte precisa ter sete grupos de testes, cada um no nível certo da pirâmide e com pelo menos o número de casos abaixo. O mínimo é um piso: o que vale é cobrir as regras e os limites, não chegar ao número.

| Nº | Grupo | Escopo | Ferramentas | Dublês permitidos | Mínimo |
| --- | --- | --- | --- | --- | --- |
| T1 | Unitário, back-end | `LancamentoService`, entidade, validação do `LancamentoRequest` e cálculo do resumo; sem contexto Spring | JUnit 5, Mockito, AssertJ, Validator do Jakarta | Repositório mockado, `Clock` fixo | 25 testes, 3 ou mais `@ParameterizedTest` |
| T2 | Integração, persistência | Consultas do repositório contra banco real | `@DataJpaTest`, H2 | Nenhum | 8 testes |
| T3 | Integração, camada web | Controlador, serialização JSON, validação, tradução de erros | `@WebMvcTest`, MockMvc | Serviço mockado | 15 testes |
| T4 | Integração, aplicação completa | Controlador, serviço, repositório e banco juntos | `@SpringBootTest`, MockMvc ou TestRestTemplate | Somente o `Clock` | 10 cenários |
| T5 | Unitário, front-end | Funções puras, hooks, componentes isolados | Vitest, Testing Library, user-event | Módulo da API mockado | 25 testes |
| T6 | Integração, front-end | Página completa com seus componentes e a camada HTTP | Vitest, Testing Library, MSW | API simulada pelo MSW | 10 cenários |
| T7 | E2E | Navegador real, front-end, back-end e banco | Selenium WebDriver, JUnit 5, Chrome | Nenhum | 8 cenários |

### T1 a T4: back-end

**T1, unitários.** Teste a lógica sem subir o Spring. O `LancamentoService` recebe por construtor um repositório (mockado) e um `Clock` (fixo, com `Clock.fixed`). As regras de campo do `LancamentoRequest` (RN-01 e RN-02) são anotações de Bean Validation: teste-as com o `Validator` do Jakarta (`Validation.buildDefaultValidatorFactory()`), sem Spring. Cubra os valores-limite:

- descrição com 2, 3, 100 e 101 caracteres, vazia e só com espaços; o `strip()` acontece no construtor do `record` (RN-01);
- valor 0, 0.01, 999999999.99, 1000000000.00 e 10.999 (RN-02);
- data de hoje, ontem, amanhã, 1999-12-31 e 2000-01-01 (RN-03, no serviço);
- saldo que termina exatamente em zero (permitido) e em -0.01 (recusado), incluindo edição que troca o tipo e exclusão de uma entrada que sustenta saídas (RN-04);
- lançamento com exatamente 30 e 31 dias (RN-05);
- resumo com `BigDecimal` sem erro de arredondamento (0.10 + 0.20 = 0.30), categorias em ordem e lista vazia (RN-06).

Use `verify(repositorio, never()).save(any())` quando a validação falha e `ArgumentCaptor` para provar o que foi salvo. O tempo vem sempre do `Clock` injetado: nos seus testes, `LocalDate.now()` sem argumento é proibido.

**T2, persistência.** Filtros combinados (tipo e período juntos), extremos inclusivos de `dataInicio` e `dataFim`, ordenação com empate de data (RN-07), paginação com última página parcial e soma por tipo em tabela vazia devolvendo zero, não `null`.

**T3, camada web.** Para cada endpoint, um teste de sucesso e um para cada erro previsto no contrato. Verifique status, cabeçalho `Location`, campos do JSON com `jsonPath`, validação campo a campo, JSON malformado, enum inválido, `size` acima de 50 e `dataInicio` posterior a `dataFim`. Prove que exceções de domínio viram 404 e 422 com o `codigo` correto e que um erro inesperado vira 500 sem stack trace.

**T4, aplicação completa.** Cenários de fluxo sem mocks: criar, consultar, editar e excluir; saldo evoluindo ao longo de várias operações; RN-04 com banco real (entrada de 100.00, saída de 100.00 aceita, saída de 0.01 recusada); RN-05 com `Clock` fixo via `@TestConfiguration`; filtros e paginação sobre massa de dados; e a rota `/api/test/reset` respondendo 404 no perfil padrão e 204 no perfil `e2e`.

### T5 e T6: front-end

**T5, unitários.** Funções de formatação (`formatarMoeda` com 0, 1234.5 e negativos; `formatarData`), a função de validação do formulário com os mesmos limites de RN-01 a RN-03, a lógica de paginação e cada componente isolado: cartão de resumo, formulário (erro por campo, botão desabilitado durante o envio, valores normalizados no envio), tabela (sinal das saídas, ações desabilitadas em lançamento fechado, estado vazio) e diálogo de confirmação. Interaja com `userEvent`, localize por papel e rótulo, e não use *snapshot* como único teste de um componente.

**T6, integração com MSW.** Renderize a página inteira e simule a API com *handlers* que guardam estado. Cenários: carregamento seguido da lista; criação com sucesso atualizando lista e resumo; erro 400 mostrando mensagens por campo; erro 422 `SALDO_INSUFICIENTE` exibido ao usuário; falha de rede com alerta e "Tentar novamente" funcionando; filtros enviando os parâmetros corretos (verifique a requisição interceptada); paginação; exclusão confirmada e exclusão cancelada.

### T7: E2E

Os testes usam Selenium WebDriver com JUnit 5 e estendem a classe `BaseE2ETest`, que já vem pronta no módulo `e2e/`. Eles rodam contra a pilha real: back-end com o perfil `e2e` e front-end construído e servido por `npm run preview` (os comandos estão no README). Antes de cada teste a base zera os lançamentos (`POST /api/test/reset`); crie a massa de dados com `ApiE2E.criarLancamento`, não pela interface. Organize os localizadores com o padrão Page Object (por exemplo, uma classe para a página principal e outra para o diálogo de confirmação) em vez de espalhá-los pelos testes. Escolha pelo menos 8 dos 9 cenários:

1. Registrar uma entrada e ver lista e resumo atualizados.
2. Registrar uma saída e ver o saldo diminuir.
3. Tentar uma saída maior que o saldo e ver a mensagem de saldo insuficiente, com a lista inalterada.
4. Enviar o formulário inválido (campos vazios, valor menor ou igual a zero) e ver os erros por campo e nenhum lançamento criado.
5. Filtrar por tipo e por período e depois limpar os filtros.
6. Editar um lançamento e ver os novos valores na tabela e no resumo.
7. Excluir com confirmação e cancelar a exclusão em outro caso.
8. Ver as ações desabilitadas em um lançamento com mais de 30 dias (criado pela API, com data calculada a partir de hoje).
9. Navegar entre páginas com 11 ou mais lançamentos.

Proibido usar esperas fixas (`Thread.sleep`): use `WebDriverWait` com `ExpectedConditions` (o método `esperar()` da base já cria um) e não misture com `implicitlyWait`. Prefira localizadores estáveis (`data-testid`, rótulos, `aria-label`) a XPath absoluto. A base já salva uma captura de tela em `e2e/target/screenshots` quando um teste falha.

### Boas práticas exigidas em todos os níveis

- Estrutura Arrange, Act, Assert (ou Given, When, Then), com um motivo de falha por teste.
- Nome que descreve o comportamento: `deveRecusarSaida_quandoSaldoFicariaNegativo` em Java e `it('recusa saída quando o saldo ficaria negativo')` em TypeScript.
- Testes independentes e determinísticos: sem depender de ordem, de rede externa, do relógio real nem de `Thread.sleep`.
- Dados de teste criados por *builders* ou *object mothers*, não copiados e colados.
- Cada RF e RN tem pelo menos um teste identificável pelo código (por exemplo, `@DisplayName("RN-04: ...")` ou `describe('RN-04', ...)`).
- Proibido: teste sem asserção, `@Disabled` ou `it.skip` sem justificativa escrita, asserção tautológica, mockar a classe que está sendo testada e testar getters e setters triviais só para inflar cobertura.

## 6. Qualidade e cobertura

A cobertura é um indicador mínimo, não a meta: uma suíte pode atingir 100% sem verificar nada. Por isso a banca confere os números abaixo e depois lê os testes.

| Medida | Meta mínima | Como medir |
| --- | --- | --- |
| Cobertura de linhas, back-end (todo o código, exceto a classe principal e o pacote `config`) | 85% | JaCoCo, relatório em `backend/target/site/jacoco/index.html` |
| Cobertura de ramos, back-end (mesmo escopo) | 75% | JaCoCo |
| Cobertura de linhas, front-end (`src/`, exceto `main.tsx` e tipos) | 80% | `npm run test:coverage` (Vitest, provider v8) |
| Cobertura de ramos, front-end | 70% | `npm run test:coverage` |
| Testes aprovados | 100%, sem testes ignorados (exceto defeitos documentados, seção 3) | `mvn verify`, `npm test`, `mvn test` em `e2e/` |
| Estabilidade | 3 execuções seguidas sem falha intermitente | Execução repetida da suíte completa |

O JaCoCo (`mvn verify`) e o Vitest (`npm run test:coverage`) já estão configurados para falhar o comando quando a meta não é atingida. Não afrouxe esses limites.

### Como a banca executa

Em uma máquina limpa, seguindo apenas o README, a banca roda estes passos, três vezes seguidas:

1. `cd backend && mvn verify`
2. `cd frontend && npm install && npm run test:coverage`
3. back-end com o perfil `e2e` e front-end construído no ar, depois `cd e2e && mvn test`

Qualquer falha em alguma das três execuções marca o teste responsável como instável (seção 9).

## 7. Entrega

Suba a branch para repositório com todo os códigos dos testes.

```text
fluxo-caixa/
├── backend/src/test/java/...   # T1 a T4: seus testes (src/main não muda)
├── frontend/src/**/*.test.tsx  # T5 e T6: seus testes, ao lado do código testado
├── e2e/src/test/java/...       # T7: seus testes Selenium e seus Page Objects
├── docs/RELATORIO.md           # seu relatório (abaixo)
└── README.md                   # fornecido
```

### docs/RELATORIO.md

De 2 a 4 páginas, com estas partes:

1. **Estratégia de testes**: como você dividiu o esforço entre os níveis e por quê; o que foi mockado em cada nível e o que foi deliberadamente exercitado de verdade.
2. **Matriz de rastreabilidade**: tabela com RF-01 a RF-07 e RN-01 a RN-07 nas linhas e, para cada um, os testes (classe e método, ou arquivo e título) que o cobrem.
3. **Técnicas de projeto de casos**: um exemplo concreto de partição de equivalência e um de valores-limite, com a tabela de casos derivada.
4. **Resultados**: cobertura obtida (com capturas dos relatórios), número de testes por grupo e tempo de execução da suíte.
5. **Experimentos de sabotagem**: altere o código de produção de propósito em pelo menos três pontos (por exemplo, troque `<` por `<=` em RN-05, remova o `strip()` da descrição, inverta o sinal de uma saída no saldo) e registre, para cada um, qual teste ficou vermelho. Se nenhum falhou, melhore a suíte. Desfaça cada alteração depois do experimento: elas não podem ser entregues.
6. **Defeitos, ambiguidades e limitações**: divergências entre o enunciado e o comportamento real (com o teste ignorado que as documenta), o que não foi testado e o risco que isso representa.
7. **Uso de IA**: ferramentas usadas, para quê e como você validou o que elas geraram (escreva "não utilizei" se for o caso).
