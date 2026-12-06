interface Props {
  /** Página atual, começando em 0 (como na API). */
  pagina: number;
  totalPaginas: number;
  onMudar: (pagina: number) => void;
}

export default function Paginacao({ pagina, totalPaginas, onMudar }: Props) {
  const total = Math.max(totalPaginas, 1);

  return (
    <nav aria-label="Paginação" className="paginacao">
      <button type="button" className="secundario" disabled={pagina <= 0} onClick={() => onMudar(pagina - 1)}>
        Anterior
      </button>
      <span data-testid="paginacao-info">
        Página {pagina + 1} de {total}
      </span>
      <button
        type="button"
        className="secundario"
        disabled={pagina + 1 >= total}
        onClick={() => onMudar(pagina + 1)}
      >
        Próxima
      </button>
    </nav>
  );
}
