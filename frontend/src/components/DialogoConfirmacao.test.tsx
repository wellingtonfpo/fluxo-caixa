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
  return { onConfirmar, onCancelar, usuario: userEvent.setup() };
}

describe('RF-05: DialogoConfirmacao', () => {
  it('é um diálogo nomeado pelo título, com a mensagem e o foco inicial nele', () => {
    renderizar();

    const dialogo = screen.getByRole('dialog', { name: 'Confirmar exclusão' });
    expect(dialogo).toHaveTextContent('Excluir "Aluguel"?');
    expect(dialogo).toHaveFocus();
  });

  it('Confirmar chama onConfirmar', async () => {
    const { onConfirmar, onCancelar, usuario } = renderizar();

    await usuario.click(screen.getByRole('button', { name: 'Confirmar' }));

    expect(onConfirmar).toHaveBeenCalledOnce();
    expect(onCancelar).not.toHaveBeenCalled();
  });

  it('Cancelar chama onCancelar', async () => {
    const { onConfirmar, onCancelar, usuario } = renderizar();

    await usuario.click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(onCancelar).toHaveBeenCalledOnce();
    expect(onConfirmar).not.toHaveBeenCalled();
  });

  it('a tecla Esc cancela (operável pelo teclado)', async () => {
    const { onCancelar, usuario } = renderizar();

    await usuario.keyboard('{Escape}');

    expect(onCancelar).toHaveBeenCalledOnce();
  });

  it('desabilita os botões enquanto processa', () => {
    renderizar(true);

    expect(screen.getByRole('button', { name: 'Confirmar' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeDisabled();
  });
});
