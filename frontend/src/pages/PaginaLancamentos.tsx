import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../api/ApiError';
import {
  atualizarLancamento,
  criarLancamento,
  excluirLancamento,
} from '../api/lancamentosApi';
import type { FiltrosLancamento, Lancamento, LancamentoEntrada } from '../api/tipos';
import CartoesResumo from '../components/CartoesResumo';
import Dialogo from '../components/Dialogo';
import DialogoConfirmacao from '../components/DialogoConfirmacao';
import FiltrosLancamentos from '../components/FiltrosLancamentos';
import FormularioLancamento from '../components/FormularioLancamento';
import Paginacao from '../components/Paginacao';
import TabelaLancamentos from '../components/TabelaLancamentos';
import { useLancamentos } from '../hooks/useLancamentos';
import { formatarMoeda } from '../utils/formatacao';

export default function PaginaLancamentos() {
  const [filtros, setFiltros] = useState<FiltrosLancamento>({});
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [sucesso, setSucesso] = useState<string | null>(null);
  const [erroAcao, setErroAcao] = useState<string | null>(null);
  const [emEdicao, setEmEdicao] = useState<Lancamento | null>(null);
  const [paraExcluir, setParaExcluir] = useState<Lancamento | null>(null);
  const [excluindo, setExcluindo] = useState(false);

  const { carregando, erro, pagina, resumo, recarregar } = useLancamentos(filtros, numeroPagina);

  // Se a última página ficou vazia (por exemplo, após excluir), volta para a anterior.
  useEffect(() => {
    if (pagina && pagina.conteudo.length === 0 && numeroPagina > 0 && pagina.totalPaginas > 0) {
      setNumeroPagina(pagina.totalPaginas - 1);
    }
  }, [pagina, numeroPagina]);

  function mudarFiltros(novos: FiltrosLancamento) {
    setFiltros(novos);
    setNumeroPagina(0);
  }

  async function registrar(dados: LancamentoEntrada) {
    await criarLancamento(dados);
    setErroAcao(null);
    setSucesso('Lançamento registrado com sucesso.');
    setNumeroPagina(0);
    recarregar();
  }

  async function salvarEdicao(dados: LancamentoEntrada) {
    if (!emEdicao) {
      return;
    }
    await atualizarLancamento(emEdicao.id, dados);
    setEmEdicao(null);
    setErroAcao(null);
    setSucesso('Lançamento atualizado com sucesso.');
    recarregar();
  }

  async function confirmarExclusao() {
    if (!paraExcluir) {
      return;
    }
    setExcluindo(true);
    try {
      await excluirLancamento(paraExcluir.id);
      setErroAcao(null);
      setSucesso('Lançamento excluído com sucesso.');
    } catch (e) {
      setSucesso(null);
      setErroAcao(e instanceof ApiError ? e.message : 'Erro inesperado ao excluir.');
    } finally {
      setExcluindo(false);
      setParaExcluir(null);
      recarregar();
    }
  }

  const fecharEdicao = useCallback(() => setEmEdicao(null), []);
  const cancelarExclusao = useCallback(() => setParaExcluir(null), []);

  return (
    <main className="pagina">
      <header>
        <h1>FluxoCaixa</h1>
        <p>Controle de entradas e saídas</p>
      </header>

      <CartoesResumo resumo={resumo} />

      <section aria-labelledby="titulo-novo" className="bloco">
        <h2 id="titulo-novo">Novo lançamento</h2>
        <FormularioLancamento
          rotuloAcessivel="Novo lançamento"
          rotuloEnvio="Registrar lançamento"
          onSubmit={registrar}
          limparAposEnviar
        />
      </section>

      <section aria-labelledby="titulo-lista" className="bloco">
        <h2 id="titulo-lista">Lançamentos</h2>

        <FiltrosLancamentos filtros={filtros} onChange={mudarFiltros} />

        {sucesso && (
          <p className="sucesso" data-testid="mensagem-sucesso" aria-live="polite">
            {sucesso}
          </p>
        )}
        {erroAcao && (
          <p role="alert" className="erro-geral" data-testid="mensagem-erro-acao">
            {erroAcao}
          </p>
        )}

        {carregando && (
          <p role="status" className="carregando">
            Carregando…
          </p>
        )}

        {erro && !carregando && (
          <div role="alert" className="erro-geral">
            <p>Não foi possível carregar os lançamentos.</p>
            <button type="button" onClick={recarregar}>
              Tentar novamente
            </button>
          </div>
        )}

        {pagina && !erro && (
          <>
            <TabelaLancamentos
              lancamentos={pagina.conteudo}
              onEditar={setEmEdicao}
              onExcluir={setParaExcluir}
            />
            <Paginacao pagina={numeroPagina} totalPaginas={pagina.totalPaginas} onMudar={setNumeroPagina} />
          </>
        )}
      </section>

      {emEdicao && (
        <Dialogo titulo="Editar lançamento" onFechar={fecharEdicao}>
          <FormularioLancamento
            rotuloAcessivel="Editar lançamento"
            rotuloEnvio="Salvar alterações"
            valoresIniciais={{
              descricao: emEdicao.descricao,
              valor: String(emEdicao.valor),
              tipo: emEdicao.tipo,
              categoria: emEdicao.categoria,
              data: emEdicao.data,
            }}
            onSubmit={salvarEdicao}
            onCancelar={fecharEdicao}
          />
        </Dialogo>
      )}

      {paraExcluir && (
        <DialogoConfirmacao
          titulo="Confirmar exclusão"
          mensagem={`Excluir "${paraExcluir.descricao}" (${formatarMoeda(paraExcluir.valor)})? Esta ação não pode ser desfeita.`}
          processando={excluindo}
          onConfirmar={confirmarExclusao}
          onCancelar={cancelarExclusao}
        />
      )}
    </main>
  );
}
