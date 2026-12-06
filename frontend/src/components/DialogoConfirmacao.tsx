import Dialogo from './Dialogo';

interface Props {
  titulo: string;
  mensagem: string;
  processando?: boolean;
  onConfirmar: () => void;
  onCancelar: () => void;
}

export default function DialogoConfirmacao({ titulo, mensagem, processando = false, onConfirmar, onCancelar }: Props) {
  return (
    <Dialogo titulo={titulo} onFechar={onCancelar}>
      <p>{mensagem}</p>
      <div className="acoes-formulario">
        <button type="button" className="perigo" onClick={onConfirmar} disabled={processando}>
          Confirmar
        </button>
        <button type="button" className="secundario" onClick={onCancelar} disabled={processando}>
          Cancelar
        </button>
      </div>
    </Dialogo>
  );
}
