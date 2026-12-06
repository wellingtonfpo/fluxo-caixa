import type { Resumo } from '../api/tipos';
import { formatarMoeda } from '../utils/formatacao';

interface Props {
  resumo: Resumo | null;
}

export default function CartoesResumo({ resumo }: Props) {
  const entradas = resumo ? formatarMoeda(resumo.totalEntradas) : '—';
  const saidas = resumo ? formatarMoeda(resumo.totalSaidas) : '—';
  const saldo = resumo ? formatarMoeda(resumo.saldo) : '—';
  const saldoNegativo = resumo !== null && resumo.saldo < 0;

  return (
    <section aria-label="Resumo financeiro" className="cartoes">
      <div className="cartao" data-testid="cartao-entradas">
        <h3>Total de entradas</h3>
        <p className="valor entrada" data-testid="valor-entradas">
          {entradas}
        </p>
      </div>
      <div className="cartao" data-testid="cartao-saidas">
        <h3>Total de saídas</h3>
        <p className="valor saida" data-testid="valor-saidas">
          {saidas}
        </p>
      </div>
      <div className={`cartao${saldoNegativo ? ' negativo' : ''}`} data-testid="cartao-saldo">
        <h3>Saldo</h3>
        <p className="valor" data-testid="valor-saldo">
          {saldo}
        </p>
      </div>
    </section>
  );
}
