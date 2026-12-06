import { useId } from 'react';
import { CATEGORIAS, TIPOS, type Categoria, type FiltrosLancamento, type TipoLancamento } from '../api/tipos';

interface Props {
  filtros: FiltrosLancamento;
  onChange: (filtros: FiltrosLancamento) => void;
}

export default function FiltrosLancamentos({ filtros, onChange }: Props) {
  const id = useId();

  return (
    <form aria-label="Filtros" className="filtros" onSubmit={(e) => e.preventDefault()}>
      <div className="campo">
        <label htmlFor={`${id}-tipo`}>Filtrar por tipo</label>
        <select
          id={`${id}-tipo`}
          value={filtros.tipo ?? ''}
          onChange={(e) => onChange({ ...filtros, tipo: e.target.value as TipoLancamento | '' })}
        >
          <option value="">Todos</option>
          {TIPOS.map((t) => (
            <option key={t.valor} value={t.valor}>
              {t.rotulo}
            </option>
          ))}
        </select>
      </div>

      <div className="campo">
        <label htmlFor={`${id}-categoria`}>Filtrar por categoria</label>
        <select
          id={`${id}-categoria`}
          value={filtros.categoria ?? ''}
          onChange={(e) => onChange({ ...filtros, categoria: e.target.value as Categoria | '' })}
        >
          <option value="">Todas</option>
          {CATEGORIAS.map((c) => (
            <option key={c.valor} value={c.valor}>
              {c.rotulo}
            </option>
          ))}
        </select>
      </div>

      <div className="campo">
        <label htmlFor={`${id}-inicio`}>Data inicial</label>
        <input
          id={`${id}-inicio`}
          type="date"
          value={filtros.dataInicio ?? ''}
          onChange={(e) => onChange({ ...filtros, dataInicio: e.target.value })}
        />
      </div>

      <div className="campo">
        <label htmlFor={`${id}-fim`}>Data final</label>
        <input
          id={`${id}-fim`}
          type="date"
          value={filtros.dataFim ?? ''}
          onChange={(e) => onChange({ ...filtros, dataFim: e.target.value })}
        />
      </div>

      <button type="button" className="secundario" onClick={() => onChange({})}>
        Limpar filtros
      </button>
    </form>
  );
}
