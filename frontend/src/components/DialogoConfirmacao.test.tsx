import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import DialogoConfirmacao from './DialogoConfirmacao';

function renderizar(processando = false) {
  const onConfirmar = vi.fn();
  const onCancelar = vi.fn();
  render(
    <DialogoConfirmacao
      titulo="Confirmar exclusão"
      mensagem='Excluir "Aluguel"?'
      processando={processando}
      onConfirmar={onConfirmar}
      onCancelar={onCancelar}
    />,
  );
  return { onConfirmar, onCancelar, user: userEvent.setup() };
}

describe('DialogoConfirmacao (RF-05)', () => {
  it('é um diálogo acessível, com título e foco inicial', () => {
    renderizar();

    const dialogo = screen.getByRole('dialog', { name: 'Confirmar exclusão' });
    expect(dialogo).toHaveAttribute('aria-modal', 'true');
    expect(dialogo).toHaveFocus();
    expect(screen.getByText('Excluir "Aluguel"?')).toBeInTheDocument();
  });

  it('Confirmar chama onConfirmar', async () => {
    const { onConfirmar, onCancelar, user } = renderizar();

    await user.click(screen.getByRole('button', { name: 'Confirmar' }));

    expect(onConfirmar).toHaveBeenCalledTimes(1);
    expect(onCancelar).not.toHaveBeenCalled();
  });

  it('Cancelar e a tecla Esc chamam onCancelar (operável pelo teclado)', async () => {
    const { onConfirmar, onCancelar, user } = renderizar();

    await user.click(screen.getByRole('button', { name: 'Cancelar' }));
    await user.keyboard('{Escape}');

    expect(onCancelar).toHaveBeenCalledTimes(2);
    expect(onConfirmar).not.toHaveBeenCalled();
  });

  it('desabilita os botões enquanto processa', () => {
    renderizar(true);

    expect(screen.getByRole('button', { name: 'Confirmar' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeDisabled();
  });
});
