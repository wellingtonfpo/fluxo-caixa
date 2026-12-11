import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Paginacao from './Paginacao';

function renderizar(pagina: number, totalPaginas: number) {
  const onMudar = vi.fn();
  render(<Paginacao pagina={pagina} totalPaginas={totalPaginas} onMudar={onMudar} />);
  return { onMudar, user: userEvent.setup() };
}

describe('Paginacao (RN-07 / RF-07)', () => {
  it('na primeira página mostra "Página 1 de 3" e desabilita Anterior', () => {
    renderizar(0, 3);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 3');
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeEnabled();
  });

  it('na última página desabilita Próxima', () => {
    renderizar(2, 3);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 3 de 3');
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
  });

  it('com zero páginas mostra "Página 1 de 1" e os dois botões desabilitados', () => {
    renderizar(0, 0);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1');
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
  });

  it('Anterior e Próxima pedem a página vizinha', async () => {
    const { onMudar, user } = renderizar(1, 3);

    await user.click(screen.getByRole('button', { name: 'Próxima' }));
    await user.click(screen.getByRole('button', { name: 'Anterior' }));

    expect(onMudar).toHaveBeenNthCalledWith(1, 2);
    expect(onMudar).toHaveBeenNthCalledWith(2, 0);
  });
});
