# Relatório de testes do FluxoCaixa — Grupo 01

A suíte integrada reuniu **174 testes**: 118 de back-end, 47 de front-end e 9 de ponta a ponta. Os 174 passaram em cada uma das três rodadas, com **zero falhas, zero erros e zero testes ignorados**. A execução do back-end incluiu os 84 casos de T1 e os 34 casos de persistência, camada web e aplicação completa implementados por Bruno em T2–T4.

A versão validada corresponde ao conteúdo do commit `66aa962` da branch `grupo01`. As três rodadas foram executadas na integração local das quatro contribuições. Após o merge do PR #4, a comparação das árvores Git confirmou que a branch oficial continha exatamente os mesmos arquivos de produção, testes e configuração usados nas execuções. [Commit oficial](https://github.com/wellingtonfpo/fluxo-caixa/commit/66aa962) · [PR de integração de T2–T4](https://github.com/wellingtonfpo/fluxo-caixa/pull/4)

## 1. Estratégia de testes

| Nível | Responsável | Escopo e estratégia |
| --- | --- | --- |
| T1 — Unitários do back-end | Caike Marinho | JUnit 5, AssertJ e Jakarta Bean Validation verificam entidade, requisição, serviço e resumo financeiro. Mockito substitui o repositório. Um relógio fixo no fuso `America/Sao_Paulo` permite reproduzir os limites de data. |
| T2 — Persistência | Bruno Jeronimo | `@DataJpaTest` exercita JPA e H2 reais para verificar consultas por ID, filtros, períodos inclusivos, agregações, ordenação e paginação. |
| T3 — Camada web | Bruno Jeronimo | `@WebMvcTest` e MockMvc exercitam o controlador com o serviço simulado. A suíte verifica códigos HTTP, cabeçalhos, serialização JSON, validação e tradução de exceções. |
| T4 — Aplicação completa | Bruno Jeronimo | `@SpringBootTest`, MockMvc e H2 exercitam controlador, serviço, repositório e banco em conjunto. A suíte verifica os dados persistidos após operações aceitas e recusadas, além da disponibilidade da rota de limpeza nos perfis padrão e `e2e`. |
| T5 — Unitários do front-end | João Pedro | Vitest e Testing Library verificam validação, formatação, componentes isolados e o hook de carregamento. Os componentes recebem dados e callbacks controlados. O teste do hook simula o módulo da API para conferir os parâmetros enviados. |
| T6 — Integração do front-end | João Pedro | A página completa é renderizada em jsdom. Página, componentes, hook e cliente HTTP executam juntos. O MSW intercepta as requisições e mantém dados independentes para cada cenário. |
| T7 — Ponta a ponta | João Victor da Silva Mineiro | Selenium WebDriver e JUnit 5 exercitam Chrome, front-end servido pelo Vite Preview, Spring Boot no perfil `e2e` e H2. `BaseE2ETest` abre o Chrome uma vez por classe. Antes de cada teste, limpa a base pela API e abre a página. `ApiE2E` prepara a massa inicial. Os Page Objects `PaginaLancamentos` e `DialogoExclusao` concentram as ações da interface, com esperas explícitas. João Victor também consolidou o relatório. |

A regra de saldo mostra como os níveis se complementam. T1 verifica a decisão do serviço ao receber uma saída acima do saldo. T4 verifica a resposta HTTP 422 e confirma que o banco preserva a entrada original. T7 confere a mensagem apresentada ao usuário e verifica, após recarregar a página, que a saída recusada continua ausente.

## 2. Matriz de rastreabilidade

As abreviações abaixo identificam as classes e os arquivos usados na matriz.

- **T1:** S = `LancamentoServiceTest`, D = `LancamentoRequestValidationTest`, R = `LancamentoResumoTest`.
- **T2–T4:** P = `LancamentoRepositoryIntegrationTest`, W = `LancamentoControllerWebTest`, A = `ApplicationIntegrationTest`.
- **T5–T7:** V = `validacao.test.ts`, C = `componentes.test.tsx`, F = `PaginaLancamentos.test.tsx`, E = `LancamentosE2ETest`.

| Requisito ou regra | Testes representativos do back-end | Testes representativos do front-end ou E2E |
| --- | --- | --- |
| RF-01 — Registrar lançamento | S.`devePersistirEntradaNormalizadaEPropagarRetornoDoRepositorio`, W.`criarRetorna201LocationEJson` | E.`deveRegistrarEntrada`, E.`deveRegistrarSaida` |
| RF-02 — Listar, filtrar e paginar | A.`filtrosCombinadosEPeriodoInclusivo`, P.`inicioEFimDoPeriodoSaoInclusivos` | E.`deveFiltrarPorTipoEPeriodoELimpar`, E.`deveNavegarEntrePaginas` |
| RF-03 — Consultar por ID | P.`buscaPorIdPersistido`, W.`buscarRetornaLancamento`, W.`buscarAusenteRetorna404Traduzido` | A edição na interface usa os dados da linha selecionada. A consulta por ID é exercitada na API. |
| RF-04 — Editar lançamento | W.`atualizarRetornaJsonAtualizado`, A.`fluxoCompletoCriaConsultaEditaEExclui` | E.`deveEditarLancamento` |
| RF-05 — Excluir lançamento | W.`excluirRetorna204SemCorpo`, A.`fluxoCompletoCriaConsultaEditaEExclui` | E.`deveExcluirAposConfirmacao`, E.`deveManterAoCancelarExclusao` |
| RF-06 — Resumo financeiro | R.`deveSomarDecimaisComPrecisaoEEscalaMonetaria`, A.`saldoEvoluiEmOperacoesSucessivas` | F — “RF-02 e RF-06 envia todos os filtros à lista e apenas o período ao resumo” |
| RF-07 — Interface web | — | F — “RF-07 associa os erros HTTP 400 aos campos correspondentes” e “RF-07 recupera de uma falha de rede ao tentar novamente” |
| RN-01 — Descrição | D.`deveValidarLimitesDaDescricao`, W.`rejeitaDescricaoCurta` | C — “RN-01 e RN-02 normaliza descrição e valor no envio” |
| RN-02 — Valor monetário | D.`deveValidarLimitesDoValor`, W.`rejeitaValorComTresCasas` | V — grupo “T5 · RN-02 valor”, casos parametrizados “aceita %s” e “rejeita %j” |
| RN-03 — Data do lançamento | S.`deveValidarLimitesDaDataNoFusoDeSaoPaulo`, A.`recusaLancamentoComDataFutura` | V — grupo “T5 · RN-03 data”, com casos de aceitação e rejeição |
| RN-04 — Saldo não negativo | A.`permiteSaidaQueZeraSaldo`, A.`recusaSaidaQueDeixaSaldoNegativo` | E.`deveRecusarSaidaSemSaldo` |
| RN-05 — Janela de edição e exclusão | S.`deveValidarJanelaDeEdicao`, S.`deveValidarJanelaDeExclusao`, A.`recusaEdicaoForaDaJanelaDeTrintaDias` | C — “RN-05 habilita ações aos 30 dias e explica o bloqueio aos 31”, E.`deveBloquearAcoesDeLancamentoFechado` |
| RN-06 — Totais por categoria | R.`deveAgruparTiposEOrdenarCategoriasComMovimento`, P.`agrupaTotaisPorCategoriaETipo`, A.`resumoAgrupaPorCategoriaETipo` | A agregação é verificada na API. |
| RN-07 — Ordenação e paginação | P.`listaOrdenaPorDataEIdDescendentesEmEmpate`, P.`paginaComUltimaPaginaParcial`, W.`tamanhoMaiorQueLimiteRetorna400` | F — “RF-02 e RN-07 navega até a segunda página e retorna à primeira”, E.`deveNavegarEntrePaginas` |

## 3. Técnicas de projeto de casos

**Partição de equivalência.** Para o campo de valor, a suíte distingue ausência, precisão inválida, valor fora do intervalo e valor aceito. Isso verifica tanto a decisão de aceitar ou rejeitar a entrada quanto o motivo apresentado ao usuário.

| Classe | Valor informado | Resultado esperado |
| --- | --- | --- |
| Ausente | Campo vazio | Informar obrigatoriedade. |
| Precisão inválida | `10.999` | Rejeitar as três casas decimais. |
| Não positivo | `-0,01` | Informar erro de valor mínimo. |
| Acima do máximo | `1000000000.00` | Informar erro de valor máximo. |
| Válido | `0,01` | Aceitar um centavo. |

**Análise de valores-limite.** Os pares escolhidos exercitam a transição entre aceitação e rejeição. Para a descrição, o comprimento é medido após remover os espaços das extremidades.

| Regra | Casos derivados | Resultado esperado |
| --- | --- | --- |
| Comprimento mínimo da descrição | 2 e 3 caracteres | Rejeitar 2 e aceitar 3. |
| Comprimento máximo da descrição | 100 e 101 caracteres | Aceitar 100 e rejeitar 101. |
| Saldo disponível de R$ 100,00 | Saídas de R$ 100,00 e R$ 100,01 | Aceitar a saída que zera o saldo e recusar a que deixaria o saldo negativo em um centavo. |
| Janela de edição e exclusão | Lançamentos de 30 e 31 dias | Permitir as ações no último dia da janela e bloqueá-las no dia seguinte. |

## 4. Resultados e evidências

### Distribuição dos 174 testes

| Nível | Mínimo do desafio | Casos aprovados por rodada integrada |
| --- | --- | ---: |
| T1 — Unitários do back-end | 25 testes, com pelo menos 3 parametrizados | 84 |
| T2 — Persistência | 8 testes | 8 |
| T3 — Camada web | 15 testes | 15 |
| T4 — Aplicação completa | 10 cenários | 11 |
| T5 — Unitários do front-end | 25 testes | 36 |
| T6 — Integração do front-end | 10 cenários | 11 |
| T7 — Ponta a ponta | 8 cenários | 9 |
| **Total** | | **174** |

Em T1, os 84 casos correspondem às execuções de 42 métodos, dos quais 13 são parametrizados. Em T7, os nove testes cobrem oito cenários: cadastro de entrada, cadastro de saída, saldo insuficiente, filtros e limpeza, edição, exclusão, bloqueio de lançamento fechado e paginação. A exclusão possui dois testes independentes para verificar os efeitos de confirmar e de cancelar.

### Estabilidade da suíte integrada

Em 11/12/2026, foram executados `mvn verify` no back-end, `npm run test:coverage` no front-end e `mvn test` no módulo `e2e`. O back-end permaneceu no perfil `e2e` e o front-end compilado foi servido pelo Vite Preview durante os testes de navegador.

| Rodada | Back-end — Maven total | Front-end — Vitest | E2E — Maven total | Resultado |
| --- | --- | --- | --- | --- |
| 1 | 118 testes em 25,206 s | 47 testes em 2,72 s | 9 testes em 29,018 s | 174 aprovados |
| 2 | 118 testes em 12,546 s | 47 testes em 2,57 s | 9 testes em 10,169 s | 174 aprovados |
| 3 | 118 testes em 12,093 s | 47 testes em 2,42 s | 9 testes em 8,530 s | 174 aprovados |

O ambiente usou Java 21, Maven 3.9.11, Node 24.24.0 e Chrome Headless Shell 131. Como o ambiente restringia o carregamento automático do agente do Mockito, o agente foi informado na inicialização da JVM por `JAVA_TOOL_OPTIONS`. As execuções mantiveram os limites de cobertura configurados no projeto. [Logs das três rodadas por módulo](evidencias/JoãoVictor/integracao-local/)

### Cobertura integrada

| Camada | Linhas cobertas | Meta de linhas | Ramos cobertos | Meta de ramos |
| --- | ---: | ---: | ---: | ---: |
| Back-end — JaCoCo | **97,94%** (190/194) | 85% | **95,74%** (45/47) | 75% |
| Front-end — Vitest | **96,77%** (210/217) | 80% | **88,88%** (136/153) | 70% |

**Figura 1 — Cobertura do back-end com T1, T2, T3 e T4 integrados**

<img src="evidencias/JoãoVictor/integracao-local/cobertura-jacoco.png" alt="JaCoCo da suíte integrada do back-end" width="560">

[Dados de cobertura do JaCoCo em CSV](evidencias/JoãoVictor/integracao-local/jacoco.csv)

**Figura 2 — Cobertura do front-end com T5 e T6 integrados**

<img src="evidencias/JoãoVictor/integracao-local/cobertura-vitest.png" alt="Vitest da suíte integrada do front-end" width="560">

### Evidências das contribuições individuais

| Contribuição | Medição e arquivos |
| --- | --- |
| Caike — T1 | As três rodadas individuais aprovaram 84 casos cada. A medição final isolada registrou 66,49% das linhas e 68,09% dos ramos do back-end, com 100% nas duas métricas no `LancamentoService`. As imagens da etapa 05 antecedem o XML final. [Terminal](evidencias/CaikeMarinho/11-terminal84testes.png) · [JaCoCo global da etapa 05](evidencias/CaikeMarinho/12-jacoco-global-etapa05.png) · [JaCoCo do serviço](evidencias/CaikeMarinho/13-jacoco-service-etapa05.png) · [XML final](evidencias/CaikeMarinho/Final3-jacoco.xml) |
| Bruno — T2 a T4 | Na execução individual, `mvn verify` aprovou os 34 casos em 20,451 s. O JaCoCo registrou 95,36% das linhas (185/194) e 82,98% dos ramos (39/47). Bruno produziu os resumos visuais a partir do log e do CSV dessa execução. [Resultado do Maven](evidencias/Bruno/resultado-maven-verify.png) · [Cobertura JaCoCo](evidencias/Bruno/cobertura-jacoco.png) |
| João Pedro — T5 e T6 | O Vitest aprovou 47 casos em cada rodada, com durações de 4,87 s, 4,72 s e 4,69 s. A cobertura foi de 96,77% das linhas e 88,88% dos ramos. A tipagem e o build também passaram. [Captura do Vitest](evidencias/JoãoPedro/cobertura-frontend.jpeg) |
| João Victor — T7 | Os nove testes passaram nas três rodadas. A classe levou 11,320 s, 10,990 s e 8,848 s. Os tempos totais do Maven foram 22,088 s, 14,679 s e 12,242 s. O Selenium registrou um aviso de compatibilidade do Chrome DevTools Protocol e as três execuções terminaram com `BUILD SUCCESS`. [Captura do IntelliJ](evidencias/JoãoVictor/t7-maven-testes.jpeg) · [Rodada 1](evidencias/JoãoVictor/t7-maven-rodada-01.txt) · [Rodada 2](evidencias/JoãoVictor/t7-maven-rodada-02.txt) · [Rodada 3](evidencias/JoãoVictor/t7-maven-rodada-03.txt) |

## 5. Experimentos de sabotagem

Caike aplicou três alterações temporárias em uma cópia da revisão `9edf6d0`. Cada execução descobriu os 84 casos de T1. As alterações foram desfeitas após a coleta dos resultados.

| Alteração proposital | Testes que detectaram a mudança | Resultado observado |
| --- | --- | --- |
| Remover `strip()` da descrição | `deveValidarDescricaoAposRemoverEspacosNasExtremidades`, entre outros | Sete casos falharam quando os espaços das extremidades passaram a afetar a descrição. [Log S01](evidencias/CaikeMarinho/14-sabotagem-s01-descricao.txt) |
| Bloquear operações aos 30 dias exatos | `deveValidarJanelaDeEdicao` e `deveValidarJanelaDeExclusao` | Duas operações permitidas no último dia da janela lançaram `LancamentoFechadoException`. [Log S02](evidencias/CaikeMarinho/15-sabotagem-s02-janela-edicao.txt) |
| Contabilizar saídas como positivas | `deveAplicarSinalAoEfeitoNoSaldo`, `deveRecusarSaidaQueDeixaSaldoNegativoEmUmCentavo` e `deveRecusarTrocaDeEntradaPorSaidaComSaldoNegativo` | Três casos falharam ao verificar o efeito da saída e a proteção contra saldo negativo. [Log S03](evidencias/CaikeMarinho/16-sabotagem-s03-sinal-saida.txt) |

João Pedro realizou três experimentos em uma cópia temporária do front-end. Em `componentes.test.tsx`, o teste da janela de 30 dias detectou o bloqueio antecipado, o teste de normalização detectou a remoção de `trim()` e o teste de exibição de saída detectou a perda do sinal negativo.

Em uma cópia de referência do E2E, com apoio do Codex, `deveBloquearAcoesDeLancamentoFechado` detectou a liberação indevida aos 31 dias, `deveFiltrarPorTipoEPeriodoELimpar` detectou a omissão do filtro por tipo e `deveManterAoCancelarExclusao` detectou que o botão Cancelar havia passado a excluir o registro. Esses experimentos ocorreram separadamente das rodadas de estabilidade. Bruno não registrou sabotagens próprias em T2–T4.

## 6. Defeitos, ambiguidades e limitações

Nenhum defeito de produção foi confirmado nos cenários executados. A revisão identificou as seguintes lacunas de verificação.

| Área | Limitação e risco |
| --- | --- |
| Respostas HTTP | T3 não exercita isoladamente todas as respostas 422 nem o erro 500 sem exposição de stack trace. Uma regressão na tradução desses erros pode passar pela suíte do controlador. |
| Janela de 30 dias | T1 e T5 verificam a aceitação aos 30 dias. T4 verifica a recusa aos 31 dias. Falta verificar em T4 a persistência de uma operação executada exatamente no último dia permitido. |
| Agregação com base vazia | Em T2, o teste exige zero para entradas e verifica apenas que a soma das saídas não é nula. Um valor incorreto de saída, diferente de zero, poderia passar nesse caso. |
| Ordenação em T4 | O cenário de paginação de T4 verifica o tamanho da página e a quantidade de resultados. O desempate por ID para registros de mesma data é exercitado em T2 e T7. |
| Formulário inválido em navegador real | A validação de campos foi exercitada no front-end. O envio de formulário inválido ficou fora dos oito cenários E2E selecionados. |

## 7. Uso de IA e versionamento

Caike utilizou ChatGPT para planejamento e revisão e Codex para implementação assistida, execução e coleta de evidências. Validou os resultados com rodadas repetidas, inspeção do JaCoCo e experimentos de sabotagem.

Bruno utilizou assistência de IA no desenvolvimento dos testes de integração e na organização de sua contribuição. Conferiu os resultados no Maven, Surefire e JaCoCo.

João Pedro utilizou Codex para derivar casos, escrever testes e preparar a documentação, com consulta às bibliotecas via Context7. A validação incluiu tipagem, build, cobertura e detecção das três sabotagens.

João Victor utilizou ChatGPT/Codex para interpretar o enunciado, desenvolver e revisar os testes E2E e os Page Objects e consolidar o relatório. Conferiu os nove testes no IntelliJ e em três rodadas do Maven.

| Branch | Commit consultado em 11/12/2026 | Situação |
| --- | --- | --- |
| `grupo01` | `66aa962` | Revisão oficial com T1 a T7 |
| `grupo01-t1-caike` | `d14d1d0` | Integrada à `grupo01` |
| `grupo01-t2,t3,t4-bruno` | `e069ee1` | Integrada à `grupo01` pelo PR #4 |
| `grupo01-t5-t6-joaopedro` | `ae25faf` | Integrada à `grupo01` |
| `grupo01-t7-joao` | `8a897ea` | Integrada à `grupo01` |

A árvore Git usada para conferir a correspondência entre a versão testada e a revisão oficial foi `6db8a20b43dada6898e73ff043eea3b28420e4bf`. Os critérios de execução, cobertura e avaliação constam no [README do projeto](https://github.com/wellingtonfpo/fluxo-caixa/blob/66aa962/README.md) e no [Desafio Técnico Final – Controle de Fluxo de Caixa](https://github.com/wellingtonfpo/fluxo-caixa/blob/66aa962/Desafio%20T%C3%A9cnico%20Final%20%E2%80%93%20Controle%20de%20Fluxo%20de%20Caixa.md).