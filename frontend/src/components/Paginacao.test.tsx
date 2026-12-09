import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import Paginacao from './Paginacao';

describe('Paginacao', () => {
  it('mostra "Página X de Y" com a página atual começando em 1', () => {
    render(<Paginacao pagina={1} totalPaginas={3} onMudar={() => {}} />);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 2 de 3');
  });

  it('com totalPaginas=0 mostra "Página 1 de 1" e desabilita os dois botões', () => {
    render(<Paginacao pagina={0} totalPaginas={0} onMudar={() => {}} />);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1');
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
  });

  it('desabilita "Anterior" na primeira página e habilita "Próxima"', () => {
    render(<Paginacao pagina={0} totalPaginas={2} onMudar={() => {}} />);

    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeEnabled();
  });

  it('desabilita "Próxima" na última página e habilita "Anterior"', () => {
    render(<Paginacao pagina={1} totalPaginas={2} onMudar={() => {}} />);

    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeEnabled();
  });

  it('chama onMudar com a página anterior e a próxima (índices de 0)', async () => {
    const onMudar = vi.fn();
    const usuario = userEvent.setup();
    render(<Paginacao pagina={1} totalPaginas={3} onMudar={onMudar} />);

    await usuario.click(screen.getByRole('button', { name: 'Próxima' }));
    await usuario.click(screen.getByRole('button', { name: 'Anterior' }));

    expect(onMudar).toHaveBeenNthCalledWith(1, 2);
    expect(onMudar).toHaveBeenNthCalledWith(2, 0);
  });

  it('é uma navegação com rótulo acessível', () => {
    render(<Paginacao pagina={0} totalPaginas={1} onMudar={() => {}} />);

    expect(screen.getByRole('navigation', { name: 'Paginação' })).toBeInTheDocument();
  });
});
