import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import Paginacao from './Paginacao';

describe('RF-07 / RN-07: paginação', () => {
  it('na primeira página mostra "Página 1 de 3", com Anterior desabilitado e Próxima habilitada', () => {
    render(<Paginacao pagina={0} totalPaginas={3} onMudar={vi.fn()} />);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 3');
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeEnabled();
  });

  it('na última página desabilita "Próxima" e habilita "Anterior"', () => {
    render(<Paginacao pagina={2} totalPaginas={3} onMudar={vi.fn()} />);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 3 de 3');
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeEnabled();
  });

  it('com zero páginas mostra "Página 1 de 1" (e não "de 0") e os dois botões desabilitados', () => {
    render(<Paginacao pagina={0} totalPaginas={0} onMudar={vi.fn()} />);

    expect(screen.getByTestId('paginacao-info')).toHaveTextContent('Página 1 de 1');
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled();
  });

  it('clicar em "Próxima" chama onMudar(1) e "Anterior" chama onMudar com a página anterior', async () => {
    const user = userEvent.setup();
    const onMudar = vi.fn();
    const { rerender } = render(<Paginacao pagina={0} totalPaginas={3} onMudar={onMudar} />);

    await user.click(screen.getByRole('button', { name: 'Próxima' }));
    expect(onMudar).toHaveBeenLastCalledWith(1);

    rerender(<Paginacao pagina={1} totalPaginas={3} onMudar={onMudar} />);
    await user.click(screen.getByRole('button', { name: 'Anterior' }));
    expect(onMudar).toHaveBeenLastCalledWith(0);
  });
});
