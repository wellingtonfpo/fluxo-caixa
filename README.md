# FluxoCaixa: desafio de testes

Aplicação de controle de fluxo de caixa (entradas e saídas), **já implementada**, usada como avaliação final de
*Testes e Qualidade de Software*. Seu trabalho é escrever a suíte de testes. O enunciado completo (requisitos,
contrato da API, número mínimo de testes e rubrica) está no documento do desafio.

Regras e maiores detalhes sobre o desafio arquivo: 
- [Desafio Técnico Final – Controle de Fluxo de Caixa](./Desafio%20Técnico%20Final%20–%20Controle%20de%20Fluxo%20de%20Caixa.md)

## Estrututra de pastas
```
fluxo-caixa/
├── backend/    Spring Boot 3.4 + Java 21 (API REST, H2 em memória)
├── frontend/   React 19 + TypeScript + Vite (Vitest, Testing Library e MSW já configurados)
├── e2e/        Selenium WebDriver + JUnit 5 (infraestrutura pronta, sem testes)
└── docs/       coloque aqui o seu RELATORIO.md
```

> **Regra de ouro:** não altere o código de produção (`backend/src/main` e `frontend/src`, exceto arquivos de
> teste). Se achar que há um defeito, registre-o no relatório com o teste que o revela.

## Pré-requisitos

| Ferramenta | Versão |
| --- | --- |
| JDK | 21 |
| Maven | 3.9+ |
| Node.js | 20 ou superior (com npm) |
| Google Chrome | versão atual (o Selenium Manager baixa o driver sozinho) |

## Executar a aplicação

Back-end (porta 8080):

```bash
cd backend
mvn spring-boot:run
```

Front-end (porta 5173), em outro terminal:

```bash
cd frontend
npm install
npm run dev
```

Abra http://localhost:5173. A API aponta para `http://localhost:8080`; para mudar, defina `VITE_API_URL`.

## Executar os testes

| Grupo | Onde escrever | Comando |
| --- | --- | --- |
| T1 a T4 (back-end) | `backend/src/test/java/br/edu/ads/fluxocaixa/` | `cd backend && mvn verify` |
| T5 e T6 (front-end) | ao lado do código, `src/**/*.test.ts(x)` | `cd frontend && npm test` |
| T7 (E2E, Selenium) | `e2e/src/test/java/br/edu/ads/fluxocaixa/e2e/` | veja abaixo |

Cobertura:

- Back-end: `mvn verify` gera `backend/target/site/jacoco/index.html` e **falha** se a cobertura ficar abaixo de
  85% das linhas ou 75% dos ramos (a verificação só passa a valer quando existem testes).
- Front-end: `npm run test:coverage` gera `frontend/coverage/index.html` e falha abaixo de 80% das linhas ou 70%
  dos ramos.

### Testes E2E (Selenium)

1. Back-end com o perfil `e2e` (habilita `POST /api/test/reset`):

   ```bash
   cd backend
   mvn spring-boot:run -Dspring-boot.run.profiles=e2e
   ```

2. Front-end construído e servido na porta 5173:

   ```bash
   cd frontend
   npm run build
   npm run preview
   ```

3. Testes:

   ```bash
   cd e2e
   mvn test                          # Chrome sem janela
   mvn test -De2e.headless=false     # Chrome visível, bom para depurar
   ```

Opções: `-De2e.frontUrl=...` e `-De2e.apiUrl=...` mudam os endereços. Crie suas classes de teste estendendo
`BaseE2ETest`: ela abre o Chrome, zera a base e abre a aplicação antes de cada teste, e salva uma captura de tela
em `e2e/target/screenshots` quando um teste falha. `ApiE2E` cria massa de dados pela API.

## Guia de seletores para o Selenium e para a Testing Library

A interface usa rótulos e papéis (roles) acessíveis. Para o Selenium, que não tem `getByRole`, use também os
`data-testid` abaixo (`By.cssSelector("[data-testid='valor-saldo']")`).

| Elemento | Como localizar |
| --- | --- |
| Formulário de cadastro | `form[aria-label="Novo lançamento"]`; campos pelos rótulos Descrição, Valor (R$), Tipo, Categoria, Data; botão "Registrar lançamento" |
| Formulário de edição | `div[role=dialog]` com `form[aria-label="Editar lançamento"]`; botão "Salvar alterações" |
| Erro de um campo | `[data-testid="erro-descricao"]`, `erro-valor`, `erro-tipo`, `erro-categoria`, `erro-data` |
| Erro vindo da API no formulário | `[data-testid="erro-formulario"]` (`role=alert`) |
| Cartões de resumo | `valor-entradas`, `valor-saidas`, `valor-saldo` |
| Linhas da tabela | `[data-testid="linha-lancamento"]` (uma por lançamento) |
| Ações da linha | botões com `aria-label` "Editar <descrição>" e "Excluir <descrição>" |
| Confirmação de exclusão | `div[role=dialog]` com botões "Confirmar" e "Cancelar" |
| Mensagem de sucesso | `[data-testid="mensagem-sucesso"]` |
| Erro de uma ação (por exemplo, excluir) | `[data-testid="mensagem-erro-acao"]` |
| Filtros | `form[aria-label="Filtros"]`: Filtrar por tipo, Filtrar por categoria, Data inicial, Data final, "Limpar filtros" |
| Paginação | `nav[aria-label="Paginação"]`: botões Anterior e Próxima; texto em `[data-testid="paginacao-info"]` |
| Carregando, vazio, erro | `role=status` ("Carregando…"), texto "Nenhum lançamento encontrado.", `role=alert` com "Tentar novamente" |

Observações úteis:

- Valores em reais usam um espaço não separável (U+00A0) entre `R$` e o número: `"R$ 1.234,56"` com um caractere
  especial no meio. Compare com cuidado.
- Campos `type="date"` são chatos no Selenium: use `BaseE2ETest.preencherData(campo, "2026-12-05")`.
- "Hoje" é calculado no back-end no fuso `America/Sao_Paulo` e no front-end no fuso do navegador.
