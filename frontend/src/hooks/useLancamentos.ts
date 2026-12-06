import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../api/ApiError';
import { listarLancamentos, obterResumo } from '../api/lancamentosApi';
import type { FiltrosLancamento, Lancamento, Pagina, Resumo } from '../api/tipos';

export const TAMANHO_PAGINA = 10;

interface Estado {
  carregando: boolean;
  erro: ApiError | null;
  pagina: Pagina<Lancamento> | null;
  resumo: Resumo | null;
}

/** Carrega a página de lançamentos e o resumo (que respeita apenas o período) de uma só vez. */
export function useLancamentos(filtros: FiltrosLancamento, numeroPagina: number) {
  const [estado, setEstado] = useState<Estado>({
    carregando: true,
    erro: null,
    pagina: null,
    resumo: null,
  });
  const [versao, setVersao] = useState(0);

  const { tipo, categoria, dataInicio, dataFim } = filtros;

  useEffect(() => {
    let cancelado = false;
    setEstado((atual) => ({ ...atual, carregando: true, erro: null }));

    Promise.all([
      listarLancamentos({ tipo, categoria, dataInicio, dataFim }, numeroPagina, TAMANHO_PAGINA),
      obterResumo({ dataInicio, dataFim }),
    ])
      .then(([pagina, resumo]) => {
        if (!cancelado) {
          setEstado({ carregando: false, erro: null, pagina, resumo });
        }
      })
      .catch((e: unknown) => {
        if (!cancelado) {
          const erro = e instanceof ApiError ? e : new ApiError(0, 'REDE', 'Erro inesperado.');
          setEstado((atual) => ({ ...atual, carregando: false, erro }));
        }
      });

    return () => {
      cancelado = true;
    };
  }, [tipo, categoria, dataInicio, dataFim, numeroPagina, versao]);

  const recarregar = useCallback(() => setVersao((v) => v + 1), []);

  return { ...estado, recarregar };
}
