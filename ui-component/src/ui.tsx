import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useId,
  useRef,
  useState,
  type ComponentProps,
  type ReactNode,
} from "react";
import { X } from "lucide-react";
import { useAction } from "./hooks";

export function ErrorNote({ children }: { children: ReactNode }) {
  return children ? (
    <p className="error-note" role="alert">
      {children}
    </p>
  ) : null;
}

/** The hospital's cross, in the chosen colour. */
export function Logo() {
  return (
    <svg className="logo" viewBox="0 0 32 32" aria-hidden>
      <rect width="32" height="32" rx="8" />
      <path d="M13 7h6v6h6v6h-6v6h-6v-6H7v-6h6z" />
    </svg>
  );
}

/** A person's initials. The name is always written beside it. */
export function Avatar({
  person,
  status,
}: {
  person: { firstName: string; lastName: string };
  status?: string;
}) {
  return (
    <span className="avatar" data-doctor={status} aria-hidden>
      {person.firstName.charAt(0)}
      {person.lastName.charAt(0)}
    </span>
  );
}

/** Shows loading and error states until the data is there. */
export function Loaded<T>({
  data,
  error,
  reload,
  children,
}: {
  data: T | null;
  error: string | null;
  reload: () => void;
  children: (data: T) => ReactNode;
}) {
  return (
    <>
      {error && (
        <div className="load-error">
          <ErrorNote>{error}</ErrorNote>
          <button className="button" onClick={reload}>
            Try again
          </button>
        </div>
      )}
      {data !== null ? children(data) : !error && <p className="loading">Loading…</p>}
    </>
  );
}

type FieldProps = ComponentProps<"input"> & { label: string; hint?: string };

export function Field({ label, hint, ...input }: FieldProps) {
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <input id={id} required aria-describedby={hint ? `${id}-hint` : undefined} {...input} />
      {hint && (
        <p className="hint" id={`${id}-hint`}>
          {hint}
        </p>
      )}
    </div>
  );
}

export function TextArea({ label, ...input }: ComponentProps<"textarea"> & { label: string }) {
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <textarea id={id} required rows={3} {...input} />
    </div>
  );
}

export function Dialog({
  title,
  className,
  onClose,
  children,
}: {
  title: string;
  className?: string;
  onClose: () => void;
  children: ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);
  return (
    <dialog
      ref={ref}
      className={className}
      aria-labelledby={titleId}
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
    >
      <header>
        <h2 id={titleId}>{title}</h2>
        <button className="icon-button" aria-label="Close" onClick={onClose}>
          <X aria-hidden />
        </button>
      </header>
      {children}
    </dialog>
  );
}

/** Asks before doing something that is hard to undo. */
export function ConfirmDialog({
  title,
  children,
  confirmLabel,
  cancelLabel,
  onConfirm,
  onClose,
}: {
  title: string;
  children: ReactNode;
  confirmLabel: string;
  cancelLabel: string;
  onConfirm: () => Promise<void>;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  return (
    <Dialog title={title} onClose={onClose}>
      <p>{children}</p>
      <ErrorNote>{error}</ErrorNote>
      <div className="actions">
        <button className="button danger" disabled={busy} onClick={() => run(onConfirm)}>
          {confirmLabel}
        </button>
        <button className="button" onClick={onClose}>
          {cancelLabel}
        </button>
      </div>
    </Dialog>
  );
}

const ToastContext = createContext<(message: string) => void>(() => {});
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [message, setMessage] = useState("");
  const timer = useRef<number>(undefined);
  const show = useCallback((next: string) => {
    setMessage(next);
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(() => setMessage(""), 4000);
  }, []);
  return (
    <ToastContext value={show}>
      {children}
      <div className="toast" role="status" data-shown={message !== ""}>
        {message}
      </div>
    </ToastContext>
  );
}
