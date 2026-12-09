import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import DialogoConfirmacao from './DialogoConfirmacao';

function renderizar(sobrescritas: Partial<Parameters<typeof DialogoConfirmacao>[0]> = {}) {
  const props = {
    titulo: 'Confirmar exclusão',
    mensagem: 'Excluir "Bolo"?',
    onConfirmar: vi.fn(),
    onCancelar: vi.fn(),
    ...sobrescritas,
  };
  render(<DialogoConfirmacao {...props} />);
  return props;
}

describe('DialogoConfirmacao', () => {
  it('é um diálogo modal nomeado pelo título e mostra a mensagem', () => {
    renderizar();

    const dialogo = screen.getByRole('dialog', { name: 'Confirmar exclusão' });
    expect(dialogo).toHaveAttribute('aria-modal', 'true');
    expect(dialogo).toHaveTextContent('Excluir "Bolo"?');
  });

  it('move o foco inicial para o diálogo', () => {
    renderizar();

    expect(screen.getByRole('dialog')).toHaveFocus();
  });

  it('cancela ao pressionar Escape', async () => {
    const props = renderizar();

    await userEvent.setup().keyboard('{Escape}');

    expect(props.onCancelar).toHaveBeenCalledTimes(1);
    expect(props.onConfirmar).not.toHaveBeenCalled();
  });

  it('chama onConfirmar ao clicar em Confirmar', async () => {
    const props = renderizar();

    await userEvent.setup().click(screen.getByRole('button', { name: 'Confirmar' }));

    expect(props.onConfirmar).toHaveBeenCalledTimes(1);
    expect(props.onCancelar).not.toHaveBeenCalled();
  });

  it('chama onCancelar ao clicar em Cancelar', async () => {
    const props = renderizar();

    await userEvent.setup().click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(props.onCancelar).toHaveBeenCalledTimes(1);
    expect(props.onConfirmar).not.toHaveBeenCalled();
  });

  it('desabilita os dois botões enquanto processando=true', async () => {
    const props = renderizar({ processando: true });

    expect(screen.getByRole('button', { name: 'Confirmar' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeDisabled();
    await userEvent.setup().click(screen.getByRole('button', { name: 'Confirmar' }));
    expect(props.onConfirmar).not.toHaveBeenCalled();
  });

  it('mantém os botões habilitados por padrão', () => {
    renderizar();

    expect(screen.getByRole('button', { name: 'Confirmar' })).toBeEnabled();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeEnabled();
  });
});
