import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { agora, entrada, lancamento } from '../test/dados';
import CartoesResumo from './CartoesResumo';
import DialogoConfirmacao from './DialogoConfirmacao';
import FormularioLancamento from './FormularioLancamento';
import Paginacao from './Paginacao';
import TabelaLancamentos from './TabelaLancamentos';

beforeEach(() => vi.setSystemTime(agora));
afterEach(() => vi.useRealTimers());

describe('T5 · RF-07 formulário', () => {
  const rotulos = { rotuloAcessivel: 'Cadastro', rotuloEnvio: 'Enviar' };

  it('associa os erros aos cinco campos e bloqueia o envio inválido', async () => {
    const user = userEvent.setup();
    const enviar = vi.fn();
    render(<FormularioLancamento {...rotulos} onSubmit={enviar} />);

    await user.click(screen.getByRole('button', { name: 'Enviar' }));

    expect(screen.getByLabelText('Descrição')).toHaveAccessibleDescription('deve ter entre 3 e 100 caracteres');
    expect(screen.getByLabelText('Valor (R$)')).toHaveAccessibleDescription('é obrigatório');
    expect(screen.getByLabelText('Tipo')).toHaveAccessibleDescription('é obrigatório');
    expect(screen.getByLabelText('Categoria')).toHaveAccessibleDescription('é obrigatória');
    expect(screen.getByLabelText('Data')).toHaveAccessibleDescription('é obrigatória');
    expect(enviar).not.toHaveBeenCalled();
  });

  it('RN-01 e RN-02 normaliza descrição e valor no envio', async () => {
    const user = userEvent.setup();
    const enviar = vi.fn().mockResolvedValue(undefined);
    const valores = { ...entrada(), descricao: '  Mercado  ', valor: '12,50' };
    render(<FormularioLancamento {...rotulos} valoresIniciais={valores} onSubmit={enviar} />);

    await user.click(screen.getByRole('button', { name: 'Enviar' }));

    expect(enviar).toHaveBeenCalledExactlyOnceWith(entrada({ descricao: 'Mercado', valor: 12.5 }));
  });

  it('desabilita o botão até o envio terminar', async () => {
    const user = userEvent.setup();
    let concluir!: () => void;
    const pendente = new Promise<void>((resolve) => { concluir = resolve; });
    render(<FormularioLancamento {...rotulos} valoresIniciais={{ ...entrada(), valor: '100' }} onSubmit={() => pendente} />);

    await user.click(screen.getByRole('button', { name: 'Enviar' }));
    expect(screen.getByRole('button', { name: 'Salvando…' })).toBeDisabled();

    concluir();
    await waitFor(() => expect(screen.getByRole('button', { name: 'Enviar' })).toBeEnabled());
  });
});

describe('T5 · RF-07 tabela e resumo', () => {
  it('exibe o saldo negativo em destaque', () => {
    render(<CartoesResumo resumo={{ totalEntradas: 100, totalSaidas: 125, saldo: -25, porCategoria: [] }} />);
    expect(screen.getByTestId('valor-saldo')).toHaveTextContent('-R$ 25,00');
    expect(screen.getByTestId('cartao-saldo')).toHaveClass('negativo');
  });

  it('exibe o valor da saída com sinal negativo', () => {
    render(<TabelaLancamentos lancamentos={[lancamento({ tipo: 'SAIDA', valor: 12.5 })]} onEditar={vi.fn()} onExcluir={vi.fn()} />);
    expect(screen.getByRole('cell', { name: /^-R\$\s12,50$/ })).toBeInTheDocument();
  });

  it('exibe o estado vazio', () => {
    render(<TabelaLancamentos lancamentos={[]} onEditar={vi.fn()} onExcluir={vi.fn()} />);
    expect(screen.getByText('Nenhum lançamento encontrado.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  it('RN-05 habilita ações aos 30 dias e explica o bloqueio aos 31', () => {
    const registros = [
      lancamento({ descricao: 'No limite', data: '2026-11-09' }),
      lancamento({ id: 2, descricao: 'Fechado', data: '2026-11-08' }),
    ];
    render(<TabelaLancamentos lancamentos={registros} onEditar={vi.fn()} onExcluir={vi.fn()} />);
    for (const acao of ['Editar', 'Excluir']) {
      expect(screen.getByRole('button', { name: `${acao} No limite` })).toBeEnabled();
      const bloqueado = screen.getByRole('button', { name: `${acao} Fechado` });
      expect(bloqueado).toBeDisabled();
      expect(bloqueado).toHaveAccessibleDescription(/mais de 30 dias/);
    }
  });
});

describe('T5 · RF-02 paginação', () => {
  it.each([[0, 'Próxima', 1], [2, 'Anterior', 1]] as const)('navega a partir do índice %s', async (pagina, nome, destino) => {
    const user = userEvent.setup();
    const mudar = vi.fn();
    render(<Paginacao pagina={pagina} totalPaginas={3} onMudar={mudar} />);

    await user.click(screen.getByRole('button', { name: nome }));

    expect(mudar).toHaveBeenCalledExactlyOnceWith(destino);
  });

  it('desabilita a navegação quando não há resultados', () => {
    render(<Paginacao pagina={0} totalPaginas={0} onMudar={vi.fn()} />);
    expect(screen.getByText('Página 1 de 1')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
  });
});

describe('T5 · RF-05 confirmação', () => {
  it('cancela pelo teclado sem confirmar', async () => {
    const user = userEvent.setup();
    const confirmar = vi.fn();
    const cancelar = vi.fn();
    render(<DialogoConfirmacao titulo="Excluir?" mensagem="Confirme a exclusão" onConfirmar={confirmar} onCancelar={cancelar} />);
    expect(screen.getByRole('dialog', { name: 'Excluir?' })).toHaveFocus();

    await user.keyboard('{Escape}');

    expect(cancelar).toHaveBeenCalledOnce();
    expect(confirmar).not.toHaveBeenCalled();
  });
});
