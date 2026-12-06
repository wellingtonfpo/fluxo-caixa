import { CATEGORIAS, type Lancamento } from '../api/tipos';
import { lancamentoFechado } from '../utils/datas';
import { formatarData, formatarMoeda } from '../utils/formatacao';

interface Props {
  lancamentos: Lancamento[];
  onEditar: (lancamento: Lancamento) => void;
  onExcluir: (lancamento: Lancamento) => void;
}

const MOTIVO_FECHADO = 'Lançamentos com mais de 30 dias não podem ser alterados nem excluídos.';

function rotuloCategoria(categoria: Lancamento['categoria']): string {
  return CATEGORIAS.find((c) => c.valor === categoria)?.rotulo ?? categoria;
}

export default function TabelaLancamentos({ lancamentos, onEditar, onExcluir }: Props) {
  if (lancamentos.length === 0) {
    return <p className="vazio">Nenhum lançamento encontrado.</p>;
  }

  return (
    <table aria-label="Lançamentos" className="tabela">
      <thead>
        <tr>
          <th scope="col">Data</th>
          <th scope="col">Descrição</th>
          <th scope="col">Categoria</th>
          <th scope="col">Tipo</th>
          <th scope="col" className="numerico">
            Valor
          </th>
          <th scope="col">Ações</th>
        </tr>
      </thead>
      <tbody>
        {lancamentos.map((l) => {
          const fechado = lancamentoFechado(l.data);
          const saida = l.tipo === 'SAIDA';
          return (
            <tr key={l.id} data-testid="linha-lancamento">
              <td>{formatarData(l.data)}</td>
              <td>{l.descricao}</td>
              <td>{rotuloCategoria(l.categoria)}</td>
              <td>{saida ? 'Saída' : 'Entrada'}</td>
              <td className={`numerico ${saida ? 'saida' : 'entrada'}`}>
                {formatarMoeda(saida ? -l.valor : l.valor)}
              </td>
              <td className="acoes">
                <button
                  type="button"
                  className="secundario"
                  aria-label={`Editar ${l.descricao}`}
                  disabled={fechado}
                  title={fechado ? MOTIVO_FECHADO : undefined}
                  onClick={() => onEditar(l)}
                >
                  Editar
                </button>
                <button
                  type="button"
                  className="perigo"
                  aria-label={`Excluir ${l.descricao}`}
                  disabled={fechado}
                  title={fechado ? MOTIVO_FECHADO : undefined}
                  onClick={() => onExcluir(l)}
                >
                  Excluir
                </button>
              </td>
            </tr>
          );
        })}
      </tbody>
    </table>
  );
}
