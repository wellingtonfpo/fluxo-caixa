import { useEffect, useId, useRef, type ReactNode } from 'react';

interface Props {
  titulo: string;
  onFechar: () => void;
  children: ReactNode;
}

/** Janela modal simples: foco inicial no diálogo e fechamento com a tecla Esc. */
export default function Dialogo({ titulo, onFechar, children }: Props) {
  const idTitulo = useId();
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    ref.current?.focus();
    function aoTeclar(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        onFechar();
      }
    }
    document.addEventListener('keydown', aoTeclar);
    return () => document.removeEventListener('keydown', aoTeclar);
  }, [onFechar]);

  return (
    <div className="fundo-dialogo">
      <div ref={ref} role="dialog" aria-modal="true" aria-labelledby={idTitulo} tabIndex={-1} className="dialogo">
        <h2 id={idTitulo}>{titulo}</h2>
        {children}
      </div>
    </div>
  );
}
