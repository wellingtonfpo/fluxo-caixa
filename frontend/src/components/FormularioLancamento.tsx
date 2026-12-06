import { useEffect, useId, useRef, useState, type FormEvent } from 'react';
import { ApiError } from '../api/ApiError';
import { CATEGORIAS, TIPOS, type LancamentoEntrada } from '../api/tipos';
import {
  paraEntrada,
  validarFormulario,
  type ErrosFormulario,
  type ValoresFormulario,
} from '../utils/validacao';

const VALORES_VAZIOS: ValoresFormulario = { descricao: '', valor: '', tipo: '', categoria: '', data: '' };

interface Props {
  /** Valores iniciais (edição). Sem eles, o formulário começa vazio. */
  valoresIniciais?: ValoresFormulario;
  rotuloEnvio: string;
  /** Deve rejeitar com ApiError quando a API recusar os dados. */
  onSubmit: (dados: LancamentoEntrada) => Promise<void>;
  onCancelar?: () => void;
  /** Limpa os campos depois de um envio bem-sucedido (cadastro). */
  limparAposEnviar?: boolean;
  rotuloAcessivel: string;
}

export default function FormularioLancamento({
  valoresIniciais = VALORES_VAZIOS,
  rotuloEnvio,
  onSubmit,
  onCancelar,
  limparAposEnviar = false,
  rotuloAcessivel,
}: Props) {
  const [valores, setValores] = useState<ValoresFormulario>(valoresIniciais);
  const [erros, setErros] = useState<ErrosFormulario>({});
  const [erroGeral, setErroGeral] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const montado = useRef(true);
  const id = useId();

  useEffect(() => {
    montado.current = true;
    return () => {
      montado.current = false;
    };
  }, []);

  function alterar(campo: keyof ValoresFormulario, valor: string) {
    setValores((atual) => ({ ...atual, [campo]: valor }));
  }

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault();
    setErroGeral(null);

    const errosLocais = validarFormulario(valores);
    setErros(errosLocais);
    if (Object.keys(errosLocais).length > 0) {
      return;
    }

    setEnviando(true);
    try {
      await onSubmit(paraEntrada(valores));
      if (montado.current && limparAposEnviar) {
        setValores(VALORES_VAZIOS);
        setErros({});
      }
    } catch (e) {
      if (!montado.current) {
        return;
      }
      if (e instanceof ApiError && e.erros.length > 0) {
        const doServidor: ErrosFormulario = {};
        for (const { campo, mensagem } of e.erros) {
          if (campo in VALORES_VAZIOS) {
            doServidor[campo as keyof ValoresFormulario] = mensagem;
          }
        }
        setErros(doServidor);
      }
      setErroGeral(e instanceof ApiError ? e.message : 'Erro inesperado ao salvar.');
    } finally {
      if (montado.current) {
        setEnviando(false);
      }
    }
  }

  function campoErro(campo: keyof ValoresFormulario) {
    const mensagem = erros[campo];
    return {
      'aria-invalid': mensagem ? true : undefined,
      'aria-describedby': mensagem ? `${id}-${campo}-erro` : undefined,
    } as const;
  }

  function mensagemErro(campo: keyof ValoresFormulario) {
    const mensagem = erros[campo];
    return mensagem ? (
      <span id={`${id}-${campo}-erro`} className="erro-campo" data-testid={`erro-${campo}`}>
        {mensagem}
      </span>
    ) : null;
  }

  return (
    <form onSubmit={enviar} noValidate aria-label={rotuloAcessivel} className="formulario">
      <div className="campo">
        <label htmlFor={`${id}-descricao`}>Descrição</label>
        <input
          id={`${id}-descricao`}
          type="text"
          value={valores.descricao}
          onChange={(e) => alterar('descricao', e.target.value)}
          {...campoErro('descricao')}
        />
        {mensagemErro('descricao')}
      </div>

      <div className="campo">
        <label htmlFor={`${id}-valor`}>Valor (R$)</label>
        <input
          id={`${id}-valor`}
          type="text"
          inputMode="decimal"
          value={valores.valor}
          onChange={(e) => alterar('valor', e.target.value)}
          {...campoErro('valor')}
        />
        {mensagemErro('valor')}
      </div>

      <div className="campo">
        <label htmlFor={`${id}-tipo`}>Tipo</label>
        <select
          id={`${id}-tipo`}
          value={valores.tipo}
          onChange={(e) => alterar('tipo', e.target.value)}
          {...campoErro('tipo')}
        >
          <option value="">Selecione</option>
          {TIPOS.map((t) => (
            <option key={t.valor} value={t.valor}>
              {t.rotulo}
            </option>
          ))}
        </select>
        {mensagemErro('tipo')}
      </div>

      <div className="campo">
        <label htmlFor={`${id}-categoria`}>Categoria</label>
        <select
          id={`${id}-categoria`}
          value={valores.categoria}
          onChange={(e) => alterar('categoria', e.target.value)}
          {...campoErro('categoria')}
        >
          <option value="">Selecione</option>
          {CATEGORIAS.map((c) => (
            <option key={c.valor} value={c.valor}>
              {c.rotulo}
            </option>
          ))}
        </select>
        {mensagemErro('categoria')}
      </div>

      <div className="campo">
        <label htmlFor={`${id}-data`}>Data</label>
        <input
          id={`${id}-data`}
          type="date"
          value={valores.data}
          onChange={(e) => alterar('data', e.target.value)}
          {...campoErro('data')}
        />
        {mensagemErro('data')}
      </div>

      {erroGeral && (
        <p role="alert" className="erro-geral" data-testid="erro-formulario">
          {erroGeral}
        </p>
      )}

      <div className="acoes-formulario">
        <button type="submit" disabled={enviando}>
          {enviando ? 'Salvando…' : rotuloEnvio}
        </button>
        {onCancelar && (
          <button type="button" className="secundario" onClick={onCancelar} disabled={enviando}>
            Cancelar
          </button>
        )}
      </div>
    </form>
  );
}
