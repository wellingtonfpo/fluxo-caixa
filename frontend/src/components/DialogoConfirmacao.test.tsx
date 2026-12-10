import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import DialogoConfirmacao from './DialogoConfirmacao';

function renderizar(processando = false) {
  const onConfirmar = vi.fn();
  const onCancelar = vi.fn();
  render(
    <DialogoConfirmacao
      titulo="Confirmar exclusão"
      mensagem='Excluir "Mercado"? Esta ação não pode ser desfeita.'
      processando={processando}
      onConfirmar={onConfirmar}
      onCancelar={onCancelar}
    />,
  );
  return { onConfirmar, onCancelar, user: userEvent.setup() };
}

describe('RF-05 / RF-07: diálogo de confirmação', () => {
  it('aparece como diálogo acessível, com título e mensagem', () => {
    renderizar();

    const dialogo = screen.getByRole('dialog', { name: 'Confirmar exclusão' });
    expect(dialogo).toBeInTheDocument();
    expect(dialogo).toHaveTextContent('Excluir "Mercado"? Esta ação não pode ser desfeita.');
  });

  it('"Confirmar" chama onConfirmar e "Cancelar" chama onCancelar', async () => {
    const { onConfirmar, onCancelar, user } = renderizar();

    await user.click(screen.getByRole('button', { name: 'Confirmar' }));
    expect(onConfirmar).toHaveBeenCalledTimes(1);
    expect(onCancelar).not.toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: 'Cancelar' }));
    expect(onCancelar).toHaveBeenCalledTimes(1);
  });

  it('a tecla Esc cancela (acessibilidade por teclado)', async () => {
    const { onConfirmar, onCancelar, user } = renderizar();

    await user.keyboard('{Escape}');

    expect(onCancelar).toHaveBeenCalledTimes(1);
    expect(onConfirmar).not.toHaveBeenCalled();
  });

  it('enquanto processa, os dois botões ficam desabilitados', () => {
    renderizar(true);

    expect(screen.getByRole('button', { name: 'Confirmar' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeDisabled();
  });
});
