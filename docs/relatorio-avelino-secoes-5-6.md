# Relatório – trechos do Avelino

> Rascunho para colar em `docs/RELATORIO.md` quando o grupo o criar (o arquivo é compartilhado; por isso estes
> trechos ficam à parte e evitam conflito no Git). Números medidos em 09/12/2026, só com os testes do Avelino;
> **a cobertura final do grupo (com os testes do Davi e do Mikael) precisa ser medida de novo.**
>

## 1. Estratégia de testes (trecho do Avelino: T5, T6 e T7)

| Nível | Grupo | Qtde. | O que foi mockado | O que foi exercitado de verdade |
| --- | --- | --- | --- | --- |
| Unitário front-end (componentes) | T5 | 30 | só as funções de callback (`vi.fn()`) e o relógio (`Date` congelado em 09/12/2026) | cada componente renderizado de verdade, com `userEvent`, formatação e validação reais |
| Integração front-end | T6 | 15 | a API, simulada pelo MSW com estado (POST, PUT e DELETE alteram a lista; o resumo é recalculado) | página completa, hook, componentes e a camada HTTP real (`fetch`) |
| E2E | T7 | 11 (9 cenários) | nada | Chrome, front construído (`build` + `preview`), back-end no perfil `e2e` e H2 |

- **Dublês no T5:** os componentes recebem só callbacks falsos. A regra de "hoje" (RN-05) vem do relógio congelado
  com `vi.useFakeTimers({ toFake: ['Date'] })`; congelar só o `Date` mantém o `userEvent` funcionando.
- **T6:** `onUnhandledFrame: 'error'` faz qualquer requisição não prevista derrubar o teste, e os filtros são
  conferidos pela **requisição interceptada**, não só pela tela.
- **T7:** massa de dados criada pela API (`ApiE2E`), localizadores nos Page Objects (`PaginaPrincipal` e
  `DialogoConfirmacao`), só esperas explícitas. O limite exato de 30/31 dias fica no T5, onde o relógio é fixo.

## 2. Matriz de rastreabilidade (linhas cobertas pelos testes do Avelino)

| Requisito | Testes do Avelino (arquivo › título) |
| --- | --- |
| RF-01 Registrar | `PaginaLancamentos.test.tsx` › "RF-01 / RF-06: registrar com sucesso adiciona a linha, atualiza o resumo e limpa o formulário"; `FluxoCaixaE2ETest` › "RF-01/RF-06: registrar uma entrada atualiza lista e resumo" |
| RF-02 Listar/filtrar/paginar | `PaginaLancamentos.test.tsx` › "RF-02: filtrar por tipo envia tipo=SAIDA", "RF-02 / RF-06: o período vai para a listagem e para o resumo…", "Limpar filtros volta a pedir a lista sem filtros", "RN-07: com 11 lançamentos há 2 páginas…"; `FiltrosLancamentos.test.tsx`; `Paginacao.test.tsx`; `FluxoCaixaE2ETest` › "RF-02: filtrar por tipo e por período e limpar os filtros", "RN-07/RF-02: com 11 lançamentos há 2 páginas…" |
| RF-04 Editar | `PaginaLancamentos.test.tsx` › "RF-04: editar abre o diálogo preenchido e a tabela mostra os novos valores"; `FluxoCaixaE2ETest` › "RF-04: editar um lançamento atualiza a tabela e o resumo" |
| RF-05 Excluir | `PaginaLancamentos.test.tsx` › "RF-05: excluir com confirmação…", "RF-05: cancelar a exclusão…"; `DialogoConfirmacao.test.tsx`; `FluxoCaixaE2ETest` › "RF-05: excluir com confirmação…", "RF-05: cancelar a exclusão mantém a linha" |
| RF-06 Resumo | `CartoesResumo.test.tsx`; `PaginaLancamentos.test.tsx` › "RF-02 / RF-06…"; `FluxoCaixaE2ETest` › "RF-01/RF-06…", "RF-01/RF-06: registrar uma saída diminui o saldo" |
| RF-07 Interface | todos os arquivos `*.test.tsx` de componentes, `PaginaLancamentos.test.tsx` e `FluxoCaixaE2ETest` |
| RN-01 Descrição | `FormularioLancamento.test.tsx` › "mostra erro em cada campo…"; `FluxoCaixaE2ETest` › "RN-01/RN-02: formulário vazio…" |
| RN-02 Valor | `FormularioLancamento.test.tsx` › "RN-02: rejeita valor zero", "RN-02: rejeita valor com mais de 2 casas decimais…"; `FluxoCaixaE2ETest` › "RN-02: valor zero é recusado…" |
| RN-03 Data | `FormularioLancamento.test.tsx` › "RN-03: rejeita data futura" |
| RN-04 Saldo | `FormularioLancamento.test.tsx` › "RN-04: erro 422 SALDO_INSUFICIENTE…"; `PaginaLancamentos.test.tsx` › "RN-04: mostra a mensagem de saldo insuficiente…"; `FluxoCaixaE2ETest` › "RN-04: saída maior que o saldo…" |
| RN-05 Janela de 30 dias | `TabelaLancamentos.test.tsx` › "RN-05: com 31 dias…", "RN-05: com exatamente 30 dias…"; `PaginaLancamentos.test.tsx` › "RN-05: exclusão recusada pela API (422)…"; `FluxoCaixaE2ETest` › "RN-05: lançamento antigo tem Editar e Excluir desabilitados…" |
| RN-07 Ordenação/paginação | `Paginacao.test.tsx`; `PaginaLancamentos.test.tsx` › "RN-07: com 11 lançamentos…"; `FluxoCaixaE2ETest` › "RN-07/RF-02…" |

RF-03 e RN-06 não têm teste do Avelino (ficam com Davi e Mikael).

## 4. Resultados (trecho do Avelino)

| Medida | Meta | Obtido (só testes do Avelino) |
| --- | --- | --- |
| Linhas – front-end (Vitest v8) | 80% | 96,31% |
| Ramos – front-end (Vitest v8) | 70% | 90,19% |
| Testes aprovados | 100% | 45 de 45 (front) e 11 de 11 (E2E) |
| Execuções seguidas sem falha | 3 | 3 (front) e 3 (E2E) |

| Grupo | Mínimo | Obtido | Tempo de execução |
| --- | --- | --- | --- |
| T5 (componentes, só Avelino) | 25 no grupo todo | 30 | cerca de 9 s (suíte do front inteira) |
| T6 | 10 | 15 | incluído nos 9 s acima |
| T7 | 8 | 11 (9 cenários) | 7 a 8 s (a primeira execução levou 16 s) |

![Cobertura do front-end (só testes do Avelino, 10/12/2026)](img/cobertura-frontend.png)

*Captura de `frontend/coverage/index.html` gerada por `npm run test:coverage` em 10/12/2026, só com os testes do
Avelino. Refazer a captura quando os testes do Davi e do Mikael estiverem no repositório.*

## 5. Experimentos de sabotagem (front-end)

Cada alteração foi feita isoladamente, a suíte do front-end foi executada e a alteração foi desfeita com
`git checkout` antes de qualquer commit. (Os experimentos rodaram quando a suíte tinha 44 testes; depois um
teste do formulário foi dividido em dois, e hoje são 45.)

| # | Alteração no código de produção | Teste(s) que ficaram vermelhos | Responsável |
| --- | --- | --- | --- |
| 5 | `TabelaLancamentos`: saídas sem sinal negativo (`formatarMoeda(l.valor)`) | `TabelaLancamentos.test.tsx` › "mostra a saída com sinal negativo e a entrada sem sinal" (1 de 44) | Avelino |
| 6 | `FormularioLancamento`: botão de envio sem `disabled={enviando}` | `FormularioLancamento.test.tsx` › "desabilita o botão enquanto a requisição está em andamento" (1 de 44) | Avelino |
| 7 | `useLancamentos`: o hook passa `tipo` para `obterResumo` | **nenhum** (44 de 44 passaram) – ver nota | Avelino |
| 7b | `useLancamentos` passa `tipo` **e** `obterResumo` o repassa ao query | `PaginaLancamentos.test.tsx` › "o período vai para a listagem e para o resumo, mas o tipo só vai para a listagem" (1 de 44) | Avelino |

**Nota sobre o experimento 7.** A alteração sugerida no roteiro (mandar `tipo` no hook) não muda o comportamento
da aplicação, porque `obterResumo` monta a query só com `dataInicio` e `dataFim` e descarta o resto; é uma
alteração sem efeito, e por isso nenhum teste podia falhar. Criamos a variante 7b, que também faz a função da API
repassar o `tipo`; nela o teste da página falhou, pois confere pela requisição interceptada que o resumo nunca
recebe `tipo` (RF-06: o resumo só respeita o período).

## 6. Defeitos, ambiguidades e limitações (front-end e E2E)

### 6.1 Defeitos encontrados

Nenhum defeito encontrado nos testes de componentes (T5) e de página (T6): todos os comportamentos do RF-07
verificados coincidem com o enunciado. Nenhum teste precisou de `it.skip`.

### 6.2 Ambiguidades e como decidimos

- **"Hoje" no navegador × no servidor (RN-05).** O front calcula "hoje" no fuso do navegador e o back no fuso de
  São Paulo; perto da meia-noite um lançamento de exatamente 31 dias pode oscilar. O limite exato 30/31 foi
  testado no T5 (relógio congelado em 09/12/2026 com `vi.setSystemTime`, 2026-11-09 habilitado e 2026-11-08
  desabilitado). No E2E usamos uma data claramente fechada (hoje − 40 dias) para evitar instabilidade.
- **Ordem das requisições.** Ao mudar vários filtros em sequência, as requisições podem chegar ao servidor fora de
  ordem (observado no servidor MSW). A tela mostra o estado correto, porque o hook descarta respostas obsoletas;
  por isso os testes procuram a requisição pelo conteúdo (`some`/`find`) e não pela posição (`.at(-1)`).
- **Valor com ponto de milhar.** O formulário recusa `1.000,00` ("informe um número com até 2 casas decimais");
  só aceita `1000,00` ou `1000.00`. Comportamento coerente com `converterValor`; não testado como defeito.

### 6.3 O que não foi testado e riscos

| Item não testado | Motivo | Risco |
| --- | --- | --- |
| Outros navegadores além do Chrome | fora do escopo do desafio | baixo |
| Saldo negativo "em destaque de erro" para leitor de tela | o destaque é só CSS (`.cartao.negativo` muda a cor do valor e da borda, conferido em `styles.css`), verificado pela classe; não há texto alternativo | médio (acessibilidade): o destaque visual não é anunciado |
| Explicação dos botões desabilitados | feita só com `title`; verificado o atributo, não a leitura por tecnologia assistiva | baixo/médio |
| Cenários E2E em outras resoluções | executados só no Chrome, janela 1366x900 | baixo |

## 7. Uso de IA (parágrafo do Avelino)

> O enunciado permite o uso de IA desde que declarado (seção 2); este parágrafo descreve o que de fato ocorreu.

**Ferramenta:** Claude Code (assistente de IA da Anthropic), executando na máquina do integrante Avelino.

**Para quê:** o assistente **escreveu e executou** os testes do front-end (T5 e T6: `fabricas.ts`,
`servidorFalso.ts` e os sete arquivos `*.test.tsx` do Avelino), escreveu o código do T7 (Page Objects e
`FluxoCaixaE2ETest`) e realizou os experimentos de sabotagem, a partir do guia do integrante e do código da
aplicação.

**Como validamos:** `npm run test:coverage` executado 3 vezes seguidas (45 testes passando; 96,31% das linhas e
90,19% dos ramos só com estes testes); os experimentos de sabotagem confirmaram que os testes falham quando o
código de produção está errado; T7 (Selenium + Chrome, back-end no perfil `e2e` e front construído com `build` +
`preview`) executado em 09/12/2026, **3 vezes seguidas, 11 de 11 testes passando em todas**; para rodar, o Java 21
e o Maven foram baixados e usados só nesta sessão. O integrante Avelino leu cada arquivo de teste
gerado e entendeu o que cada um verifica.

**Erros da IA corrigidos durante o trabalho:** (1) descrição "Salário" colidia com o rótulo da categoria
"Salário" na mesma linha da tabela (`findByText` achava dois elementos); (2) o roteiro sugeria `.at(-1)` para
conferir a última requisição, mas as requisições chegam fora de ordem; (3) o experimento de sabotagem 3, como
escrito, não alterava o comportamento da aplicação; (4) a opção `onUnhandledRequest: 'error'` do roteiro não existe
no MSW 3 (o nome agora é `onUnhandledFrame`): ela era ignorada em silêncio e o `npm run build` falhava no `tsc`.
Só percebemos ao rodar o build do E2E; foi corrigido e provado com um teste temporário de requisição não prevista.
