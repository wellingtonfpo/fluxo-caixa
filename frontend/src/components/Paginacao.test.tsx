import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Paginacao from './Paginacao';

function renderizar(pagina: number, totalPaginas: number) {
  const onMudar = vi.fn();
  render(<Paginacao pagina={pagina} totalPaginas={totalPaginas} onMudar={onMudar} />);
  return { onMudar, usuario: userEvent.setup() };
}

describe('RF-02: Paginacao', () => {
  it('mostra "Página X de Y" contando a partir de 1', () => {
    renderizar(1, 3);

    expect(screen.getByRole('navigation', { name: 'Paginação' })).toBeInTheDocument();
    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 2 de 3');
  });

  it('na primeira página, Anterior fica desabilitado', () => {
    renderizar(0, 3);

    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeEnabled();
  });

  it('na última página, Próxima fica desabilitado', () => {
    renderizar(2, 3);

    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeEnabled();
  });

  it('sem resultados mostra "Página 1 de 1" e desabilita os dois botões', () => {
    renderizar(0, 0);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1');
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
  });

  it('Anterior e Próxima pedem a página vizinha', async () => {
    const { onMudar, usuario } = renderizar(1, 3);

    await usuario.click(screen.getByRole('button', { name: 'Próxima' }));
    await usuario.click(screen.getByRole('button', { name: 'Anterior' }));

    expect(onMudar.mock.calls).toEqual([[2], [0]]);
  });
});
