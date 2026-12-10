# Relatório de testes do FluxoCaixa — T7

## Estratégia de testes — T7

O T7 verifica o FluxoCaixa de ponta a ponta com Selenium WebDriver e JUnit 5. Os testes executam no Chrome, com o front-end compilado e servido pelo Vite Preview, o back-end Spring Boot no perfil `e2e` e o banco H2 em memória.

O `BaseE2ETest` abre o Chrome uma vez para a classe de testes e encerra o navegador ao final. Antes de cada teste, limpa o banco pela API e abre a página da aplicação. Quando o cenário precisa de lançamentos existentes, o `ApiE2E` prepara esses dados pela API real. As ações sob teste, como cadastrar, editar, filtrar e excluir, são feitas pelo navegador. Os Page Objects `PaginaLancamentos` e `DialogoExclusao` concentram os seletores e as ações da interface. O T7 usa esperas explícitas e roda sem mocks.

## Cenários executados — T7

| Cenário | Resultado verificado |
| --- | --- |
| Cadastro de entrada | O lançamento apareceu na tabela e o saldo passou de R$ 0,00 para R$ 350,50. |
| Cadastro de saída | Uma saída de R$ 25,50 apareceu com sinal negativo na tabela e reduziu o saldo de R$ 100,00 para R$ 74,50. |
| Saldo insuficiente | A tentativa de retirar R$ 100,01 com saldo de R$ 100,00 exibiu a mensagem de erro. Após recarregar a página, somente a entrada original permaneceu na tabela. |
| Filtros por tipo e período | A tabela respeitou o tipo e o período. O resumo considerou todas as movimentações do período, inclusive a receita quando a tabela mostrava apenas saídas. Limpar os filtros restaurou a lista e o saldo anteriores. |
| Edição | A nova descrição e o valor de R$ 145,25 apareceram na tabela, e o saldo foi recalculado. |
| Exclusão | A confirmação removeu o lançamento e zerou o saldo. Em um teste separado, o cancelamento preservou o lançamento e o saldo após recarregar a página. |
| Lançamento fechado | Em um registro de 31 dias, os botões Editar e Excluir estavam desabilitados e exibiam a justificativa. |
| Paginação | Com 11 lançamentos na mesma data, a primeira página exibiu 10 e a segunda exibiu 1. O teste também verificou o retorno à primeira página e o estado dos botões nos extremos. |

## Matriz de rastreabilidade — contribuição do T7

Todos os métodos abaixo pertencem à classe `LancamentosE2ETest`.

| Requisito ou regra | Testes que o cobrem no T7 |
| --- | --- |
| RF-01 — Registrar lançamento | `deveRegistrarEntrada`, `deveRegistrarSaida` |
| RF-02 — Listar, filtrar e paginar | `deveFiltrarPorTipoEPeriodoELimpar`, `deveNavegarEntrePaginas` |
| RF-04 — Editar lançamento | `deveEditarLancamento` |
| RF-05 — Excluir lançamento | `deveExcluirAposConfirmacao`, `deveManterAoCancelarExclusao` |
| RF-06 — Resumo financeiro | `deveRegistrarEntrada`, `deveRegistrarSaida`, `deveFiltrarPorTipoEPeriodoELimpar`, `deveEditarLancamento`, `deveExcluirAposConfirmacao` |
| RF-07 — Interface web | Todos os testes da classe |
| RN-04 — Saldo total não pode ficar negativo | `deveRecusarSaidaSemSaldo` |
| RN-05 — Janela de edição e exclusão | `deveBloquearAcoesDeLancamentoFechado` |
| RN-07 — Ordenação e paginação | `deveNavegarEntrePaginas` |

## Técnicas de projeto de casos — T7

**Partição de equivalência.** Com saldo inicial de R$ 100,00 e os demais campos válidos, uma saída pode pertencer à classe de saldo suficiente ou à de saldo insuficiente.

| Classe | Valor da saída | Resultado verificado |
| --- | ---: | --- |
| Saldo suficiente | R$ 25,50 | A saída foi registrada e o saldo passou para R$ 74,50. |
| Saldo insuficiente | R$ 100,01 | A interface exibiu o erro. Após recarregar, apenas a entrada inicial permaneceu na tabela e o saldo continuou em R$ 100,00. |

**Análise de valores-limite.** A paginação exibe até 10 registros por página. Com 10 registros, espera-se uma única página. Com 11, surge a segunda página. O teste E2E exercitou o caso de 11 registros e verificou que a primeira página tinha 10, a segunda tinha 1 e era possível voltar à primeira. Como todos tinham a mesma data, o teste também verificou o desempate por ID decrescente.

## Resultados — T7

Foram executados 9 testes para 8 cenários do enunciado. A confirmação e o cancelamento da exclusão foram verificados em testes independentes.

As três rodadas foram executadas em 9 de dezembro de 2026, na branch `grupo01-t7-joao`, com `mvn test` no módulo `e2e`, usando Java 21 e o Maven integrado ao IntelliJ.

| Rodada | Aprovados | Falhas | Erros | Ignorados | Tempo dos testes | Tempo total do Maven |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 9 | 0 | 0 | 0 | 11,320 s | 22,088 s |
| 2 | 9 | 0 | 0 | 0 | 10,990 s | 14,679 s |
| 3 | 9 | 0 | 0 | 0 | 8,848 s | 12,242 s |

As três rodadas terminaram com `BUILD SUCCESS`. O Selenium emitiu um aviso sobre a versão do Chrome DevTools Protocol (CDP) durante a inicialização do navegador, e os nove testes foram aprovados em cada rodada.

## Experimentos de sabotagem — T7

Os experimentos abaixo foram executados com apoio do ChatGPT/Codex em uma cópia de referência do projeto. Em cada rodada, uma alteração temporária foi aplicada ao front-end e o teste correspondente foi executado contra a API e o banco reais. Os resultados pertencem à cópia de referência. As três execuções Maven da seção Resultados foram realizadas separadamente na branch `grupo01-t7-joao`.

| Alteração temporária | Teste que detectou a alteração | Resultado observado |
| --- | --- | --- |
| Aumentar de 30 para 31 dias o limite da janela de edição | `deveBloquearAcoesDeLancamentoFechado` | O botão Editar ficou habilitado para o lançamento de 31 dias, contrariando a regra esperada. |
| Omitir o parâmetro `tipo` na consulta de lançamentos | `deveFiltrarPorTipoEPeriodoELimpar` | A lista esperada após aplicar o filtro de tipo não apareceu dentro do tempo de espera. |
| Fazer o botão Cancelar executar a confirmação da exclusão | `deveManterAoCancelarExclusao` | O lançamento que deveria ter sido preservado não apareceu após recarregar a página. |

As alterações temporárias foram descartadas ao final dos experimentos.

## Limitações — T7

O cenário de envio de formulário inválido ficou fora dos oito cenários E2E selecionados. O caso de lançamento fechado verifica as ações da interface com um registro de 31 dias. A fronteira de 30 dias exatos deve ser verificada na matriz consolidada do grupo.

## Uso de IA — T7

O ChatGPT/Codex auxiliou na leitura do enunciado, na elaboração e revisão dos testes e dos Page Objects e na organização do relatório. O código foi implementado e executado no ambiente local ao longo dos cenários. Ao final, a suíte completa do T7 foi validada em três rodadas consecutivas pelo Maven.