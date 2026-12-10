# Relatório de Testes – FluxoCaixa

Grupo 03: Avelino, Davi e Mikael · Testes e Qualidade de Software (ADS) · Branch `grupo03`

## 1. Estratégia de testes

Seguimos a pirâmide: muitos testes pequenos e rápidos na base, alguns de integração no meio e poucos testes de ponta a ponta (E2E) no topo, só para os fluxos principais.

| Grupo | Nível | Testes | O que foi simulado | O que rodou de verdade |
| --- | --- | --- | --- | --- |
| T1 | Unitário back-end | 46 | repositório (Mockito) e relógio | regras do serviço, entidade, validação |
| T2 | Repositório | 10 | nada | consultas e somas no banco H2 |
| T3 | Controlador | 39 | serviço | rotas, JSON, validação, erros |
| T4 | Aplicação completa | 14 | só o relógio | controlador, serviço, repositório e H2 |
| T5 | Unitário front-end | 71 | funções de callback, `fetch`, relógio | funções, hook, componentes |
| T6 | Integração front-end | 15 | API falsa (MSW) | página inteira |
| T7 | E2E | 11 | nada | Chrome, front, back-end e banco |

**Detalhe dos grupos T2, T3, T4 e do cliente HTTP:**

- **T2, repositório (10 testes):** somas por tipo, filtros por tipo, categoria e período (com os dois extremos incluídos), filtros nulos, desempate por id quando as datas são iguais, última página incompleta e totais por categoria com e sem período.
- **T3, controlador (39 execuções):** cada rota com o caso de sucesso e com cada erro do contrato (400, 404, 405, 406, 415 e 422), cabeçalho `Location`, campos do JSON, validação campo a campo, JSON malformado, enum inválido, parâmetros de listagem inválidos, CORS e erro 500 sem vazar detalhes internos.
- **T4, aplicação completa (14 testes):** ciclo criar, consultar, editar e excluir; saldo evoluindo; RN-04 com banco real (saída de 100,00 aceita e de 0,01 recusada); RN-05 com 30 e 31 dias; RN-03; filtros, paginação e resumo por categoria; ordem das verificações no PUT; PUT em id inexistente; e o `/api/test/reset`, que só existe no perfil `e2e`.
- **Cliente HTTP do front-end (9 testes):** montagem da URL e da query, envio do corpo no POST, resposta 204 sem corpo, erro 422 e 400 com a lista de campos, resposta que não é JSON e falha de rede.

Para as regras que dependem da data (RN-03 e RN-05), o relógio é fixo (`Clock.fixed` no back-end, relógio congelado no front). Assim o resultado não muda de um dia para o outro. O limite de 30/31 dias é testado nos níveis baixos; no E2E fizemos o teste com uma data bem antiga, para não depender do horário.

## 2. Matriz de rastreabilidade

Cada requisito aparece com um teste do back-end e um do front-end ou E2E (há outros, estes são os principais). Todos os testes trazem o código do requisito no nome.

| Requisito | Back-end (classe.método) | Front-end / E2E (arquivo "título") |
| --- | --- | --- |
| RF-01 Registrar | `FluxoCompletoTest.deveCumprirOCicloCompletoDeUmLancamento` | `FluxoCaixaE2ETest` "RF-01/RF-06" |
| RF-02 Listar e filtrar | `LancamentoRepositoryTest.deveCombinarTipoEPeriodo` | `PaginaLancamentos.test.tsx` "RF-02" |
| RF-03 Consultar | `LancamentoControllerTest.deveBuscarPorId` | não se aplica |
| RF-04 Editar | `LancamentoControllerTest.deveAtualizarLancamento` | `FluxoCaixaE2ETest` "RF-04" |
| RF-05 Excluir | `LancamentoControllerTest.deveExcluirLancamento` | `FluxoCaixaE2ETest` "RF-05" |
| RF-06 Resumo | `LancamentoRepositoryTest.deveSomarApenasOTipoPedido` | `CartoesResumo.test.tsx` |
| RF-07 Interface | não se aplica | `PaginaLancamentos.test.tsx` |
| RN-01 Descrição | `LancamentoRequestValidacaoTest.deveValidarTamanhoDaDescricao_nosValoresLimite` | `validacao.test.ts` "RN-01" |
| RN-02 Valor | `LancamentoRequestValidacaoTest.deveValidarValor_nosValoresLimite` | `validacao.test.ts` "RN-02" |
| RN-03 Data | `LancamentoServiceTest.deveRecusarLancamento_quandoDataEhFutura` | `validacao.test.ts` "RN-03" |
| RN-04 Saldo | `LancamentoServiceTest.deveRecusarSaida_quandoSaldoFicariaNegativo` | `FluxoCaixaE2ETest` "RN-04" |
| RN-05 Janela de 30 dias | `LancamentoServiceTest.deveRecusarEdicao_quandoLancamentoTem31Dias` | `datas.test.ts` "RN-05" |
| RN-06 Resumo por categoria | `LancamentoServiceTest.deveListarCategoriasEmOrdemAlfabetica` | não se aplica |
| RN-07 Ordem e paginação | `LancamentoRepositoryTest.devePaginarComUltimaPaginaParcial` | `Paginacao.test.tsx` |

## 3. Técnicas de projeto de casos

**Partição de equivalência: efeito de um lançamento no saldo (RN-04).** Dividimos os casos em grupos que se comportam do mesmo jeito e testamos um de cada.

| Partição | Caso | Esperado | Teste |
| --- | --- | --- | --- |
| Entrada | qualquer entrada | soma no saldo | `LancamentoTest.deveSomarAoSaldo_quandoLancamentoEhEntrada` |
| Saída com saldo suficiente | saída de 100,00 com saldo de 100,00 | aceita | `LancamentoServiceTest.deveAceitarSaida_quandoSaldoFicaExatamenteZero` |
| Saída com saldo insuficiente | saída de 0,01 com saldo de 0,00 | erro `SALDO_INSUFICIENTE` | `LancamentoServiceTest.deveRecusarSaida_quandoSaldoFicariaNegativo` |

**Valores-limite: valor do lançamento (RN-02).** Teste: `LancamentoRequestValidacaoTest.deveValidarValor_nosValoresLimite`.

| Valor | Posição | Esperado |
| --- | --- | --- |
| 0,00 | abaixo do mínimo | recusa |
| 0,01 | menor valor válido | aceita |
| 999.999.999,99 | maior valor válido | aceita |
| 1.000.000.000,00 | acima do máximo | recusa |
| 10,999 | três casas decimais | recusa (não arredonda) |

## 4. Resultados

| Medida | Meta | Obtido |
| --- | --- | --- |
| Linhas, back-end (JaCoCo) | 85% | 100% |
| Ramos, back-end (JaCoCo) | 75% | 100% |
| Linhas, front-end (Vitest) | 80% | 97,2% |
| Ramos, front-end (Vitest) | 70% | 94,1% |
| Testes aprovados | todos | back-end 109 de 109; front-end 86 de 86; E2E 11 de 11 |
| Execuções seguidas sem falha | 3 | 3 de 3 (back-end, front-end e E2E) |

Tempo de execução: back-end cerca de 35 s com `mvn verify` (T3 e T4 levam cerca de 10 s cada, os outros menos de 1 s); front-end cerca de 13 s; E2E de 7 a 8 s por execução.

<img src="img/jacoco.png" width="48%"> <img src="img/cobertura-frontend-completa.png" width="48%">

Capturas: relatório do JaCoCo (`backend/target/site/jacoco/index.html`) à esquerda e do Vitest (`frontend/coverage/index.html`) à direita. As três execuções do back-end foram feitas em sequência com `mvn verify`; o E2E foi rodado três vezes pelo Avelino.

## 5. Experimentos de sabotagem

Em cada experimento mudamos o código de produção, rodamos os testes e desfizemos a mudança com `git checkout`.

| # | O que foi alterado | Testes que ficaram vermelhos |
| --- | --- | --- |
| 1 | tirado o `strip()` da descrição | 4: `LancamentoRequestValidacaoTest.deveApararDescricao_quandoTemEspacosNasPontas`, `LancamentoServiceTest.deveSalvarDadosNormalizados_quandoCriarLancamento` e outros 2 |
| 2 | `garantirAberto` passou a aceitar 31 dias | 5: `LancamentoServiceTest.deveRecusarEdicao_quandoLancamentoTem31Dias`, `LancamentoServiceTest.deveRecusarExclusao_quandoLancamentoTem31Dias`, `FluxoCompletoTest.deveFecharLancamentoAPartirDe31Dias` e outros 2 |
| 3 | saída deixou de ser negativa em `efeitoNoSaldo` | 4: `LancamentoTest.deveSubtrairDoSaldo_quandoLancamentoEhSaida`, `LancamentoServiceTest.deveRecusarSaida_quandoSaldoFicariaNegativo`, `FluxoCompletoTest.deveRecusarSaidaQueDeixariaSaldoNegativo` e outro |
| 4 | filtro `dataInicio` deixou de incluir o próprio dia | 1: `LancamentoRepositoryTest.deveIncluirExtremosDoPeriodo` |
| 5 | tabela mostrando saída sem sinal de menos | `TabelaLancamentos.test.tsx` "mostra a saída com sinal negativo" |
| 6 | botão sem `disabled` durante o envio | `FormularioLancamento.test.tsx` "desabilita o botão enquanto a requisição está em andamento" |
| 7 | hook passa `tipo` ao resumo | nenhum, porque a API já ignora o `tipo` |
| 7b | igual ao 7, mas o cliente também envia `tipo` na consulta | `PaginaLancamentos.test.tsx` "RF-02 / RF-06: o período vai para a listagem e para o resumo, mas o tipo só vai para a listagem" |

No experimento 7 nenhum teste podia falhar, porque a mudança não alterava o comportamento. Criamos o 7b, que altera, e a suíte pegou.

## 6. Defeitos, ambiguidades e limitações

- **Defeitos:** nenhum encontrado, e nenhum teste está ignorado (`@Disabled` ou `it.skip`).
- **PUT com corpo inválido em id que não existe:** o enunciado lista o 404 antes das outras verificações do PUT, mas não diz onde entra a validação do corpo. Na prática o controlador valida o corpo antes de chamar o serviço, então a resposta é 400. Consideramos uma ambiguidade, não um defeito, e fixamos o comportamento em dois testes: `FluxoCompletoTest.deveDevolver400_quandoPutTemCorpoInvalido_eIdNaoExiste` e `deveDevolver404_quandoPutTemCorpoValido_eIdNaoExiste`.
- **"Hoje" no navegador e no servidor (RN-05):** perto da meia-noite, um lançamento de exatamente 31 dias pode mudar de estado. Por isso o E2E usa uma data bem antiga.
- **Não testado:** outros navegadores além do Chrome (risco baixo) e duas exclusões ao mesmo tempo (risco médio: exigiria várias threads e um banco real).

## 7. Uso de IA

Ferramenta: Claude (Anthropic). Foi usada para consulta de inconsistências nos códigos e para revisão. Também foi usada para entender partes do código e para reescrever testes errados, a partir dos guias do grupo:

- **Avelino:** testes do front-end (T5 e T6) e E2E (T7).
- **Mikael:** testes T2, T3, T4 e `lancamentosApi.test.ts`.
- **Davi:** revisão dos testes do back-end (T1) e das funções e do hook do front-end, que levou a testes novos (página negativa, período com uma só data, descrição e valor nulos, hook).

Para validar, fizemos o seguinte: rodamos `mvn verify` (cobertura acima da meta), `npm run test:coverage` e o E2E em 3 execuções seguidas, e fizemos os experimentos de sabotagem para ver se os testes falham quando o código está errado. A IA também errou: o `onUnhandledRequest` sugerido não existe na versão do MSW usada, o correto é `onUnhandledFrame`, e o Avelino corrigiu.
