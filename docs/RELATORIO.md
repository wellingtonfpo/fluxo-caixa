# Relatório de testes do front-end — Grupo 01

## 1. Estratégia de testes

O T5 verifica as regras de validação, a formatação, os componentes isolados e o hook de carregamento. Os componentes recebem dados e callbacks controlados pelo teste. No teste do hook, apenas o módulo da API é substituído, o que permite conferir os filtros e o índice enviados a cada consulta.

O T6 renderiza a aplicação completa no jsdom. A página, os componentes, o hook e o cliente HTTP executam juntos. O MSW intercepta as requisições e mantém os lançamentos em memória durante cada cenário. Cada teste começa com seus próprios registros e usa uma data fixa. Os cenários consultam os elementos por papel e rótulo e aguardam mudanças observáveis na interface.

## 2. Matriz de rastreabilidade

| Código | Evidência em T5 e T6 |
| --- | --- |
| RF-01 | `PaginaLancamentos.test.tsx` — cadastro, limpeza do formulário e atualização da lista e do saldo. |
| RF-02 | `PaginaLancamentos.test.tsx` — carregamento, lista vazia, parâmetros de filtro e navegação. |
| RF-03 | A consulta HTTP por ID pertence à cobertura da API. A edição na interface parte dos dados da linha. |
| RF-04 | `PaginaLancamentos.test.tsx` — edição do valor e saldo atualizado. |
| RF-05 | `PaginaLancamentos.test.tsx` — confirmação envia DELETE e cancelamento mantém a linha. |
| RF-06 | `useLancamentos.test.ts` e `PaginaLancamentos.test.tsx` — somente o período chega ao resumo, e as operações atualizam o saldo. |
| RF-07 | `componentes.test.tsx` e `PaginaLancamentos.test.tsx` — validação acessível, envio em andamento, saldo negativo, tabela e recuperação de erro de rede. |
| RN-01 | `validacao.test.ts` e `componentes.test.tsx` — limites de comprimento e descrição aparada no envio. |
| RN-02 | `validacao.test.ts` e `componentes.test.tsx` — limites de valor, casas decimais e conversão de vírgula decimal. |
| RN-03 | `validacao.test.ts` — data mínima, data atual, ontem, futuro e data ausente. |
| RN-04 | `PaginaLancamentos.test.tsx` — resposta HTTP 422 exibida, com lista e saldo preservados. |
| RN-05 | `componentes.test.tsx` — ações habilitadas aos 30 dias e bloqueadas aos 31, com descrição acessível. |
| RN-06 | O cálculo e a ordem dos totais por categoria pertencem à cobertura da API. |
| RN-07 | `PaginaLancamentos.test.tsx` — página solicitada a partir de zero e tamanho de 10. A ordenação e o tamanho máximo pertencem à API. |

## 3. Técnicas de projeto de casos

A partição de equivalência para o valor diferencia ausência, formato inválido, número fora do intervalo permitido e número válido. Cada partição exercita uma resposta diferente do validador.

| Partição | Valor informado | Resultado |
| --- | --- | --- |
| Ausente | Vazio | Erro de obrigatoriedade |
| Formato inválido | `10.999` | Erro de precisão |
| Não positivo | `-0,01` | Erro de valor mínimo |
| Acima do máximo | `1000000000.00` | Erro de valor máximo |
| Válido | `0,01` | Aceito |

A análise de valores-limite verifica as duas transições de comprimento da descrição após a remoção dos espaços das pontas.

| Caracteres após aparar | Resultado |
| --- | --- |
| 2 | Rejeitada |
| 3 | Aceita |
| 100 | Aceita |
| 101 | Rejeitada |

## 4. Resultados

| Medida | Resultado |
| --- | --- |
| T5 | 36 casos aprovados |
| T6 | 11 cenários aprovados |
| Cobertura de linhas | 96,77% (meta de 80%) |
| Cobertura de ramos | 88,88% (meta de 70%) |
| Estabilidade | 47 casos aprovados em cada uma de três rodadas, sem testes ignorados |
| Tempo por rodada | 4,87 s, 4,72 s e 4,69 s |
| Build e tipagem | Aprovados |

A validação usou Node 24.16.0 e as dependências do lockfile. O comando `npm run test:coverage` na pasta `frontend` gera o relatório HTML em `frontend/coverage/index.html`.

![Resumo do relatório de cobertura do Vitest](cobertura-frontend.png)

## 5. Experimentos de sabotagem

As três mudanças foram feitas em uma cópia temporária dos fontes. A execução com a cópia apresentou as três falhas esperadas.

| Alteração proposital | Teste que falhou em `componentes.test.tsx` |
| --- | --- |
| Fechar lançamentos a partir de 30 dias, em vez de após 30 dias. | RN-05 habilita ações aos 30 dias e explica o bloqueio aos 31. |
| Remover a chamada a `trim()` da descrição no corpo do envio. | RN-01 e RN-02 normaliza descrição e valor no envio. |
| Exibir saídas com valor positivo na tabela. | Exibe o valor da saída com sinal negativo. |

## 6. Defeitos, ambiguidades e limitações

Nenhum defeito de produção foi confirmado nos cenários exercitados. A integração com MSW verifica o comportamento da interface diante das respostas HTTP especificadas. A implementação dessas respostas no servidor, a persistência e o comportamento em um navegador real são verificados pelos demais níveis da suíte do grupo.

## 7. Uso de IA

O Codex auxiliou a derivar casos do enunciado, escrever os testes e preparar este relatório. A documentação das bibliotecas foi consultada via Context7. A validação incluiu compilação TypeScript, build, três rodadas completas com cobertura e três falhas esperadas em experimentos de sabotagem.
