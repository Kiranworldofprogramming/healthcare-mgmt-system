import { useEffect, useRef, useState, type MouseEvent, type ReactNode } from "react";
import { X } from "lucide-react";

type Rows = [label: string, value: ReactNode][];

/** Labelled facts for the popped-out card. Rows without a value are left out. */
export function Details({ rows }: { rows: Rows }) {
  return (
    <dl className="details">
      {rows.map(
        ([label, value]) =>
          value && (
            <div key={label}>
              <dt>{label}</dt>
              <dd>{value}</dd>
            </div>
          ),
      )}
    </dl>
  );
}

function Popped({
  name,
  from,
  onClose,
  children,
}: {
  name: string;
  /** Where the small card is, so the large one can grow out of it. */
  from: DOMRect | undefined;
  onClose: () => void;
  children: ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    dialog.showModal();
    if (from && !matchMedia("(prefers-reduced-motion: reduce)").matches) {
      const to = dialog.getBoundingClientRect();
      const x = from.x + from.width / 2 - (to.x + to.width / 2);
      const y = from.y + from.height / 2 - (to.y + to.height / 2);
      dialog.animate(
        [
          { transform: `translate(${x}px, ${y}px) scale(${from.width / to.width})`, opacity: 0.4 },
          { transform: "none", opacity: 1 },
        ],
        { duration: 220, easing: "cubic-bezier(0.2, 0.8, 0.2, 1)" },
      );
    }
    return () => dialog.close();
  }, [from]);
  return (
    <dialog
      ref={ref}
      className="pop"
      aria-label={name}
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
      // The content covers the whole dialog, so only a click on the backdrop lands on it directly.
      onClick={(e) => e.target === e.currentTarget && onClose()}
    >
      <div className="pop-body">
        <button className="icon-button" aria-label="Close" onClick={onClose}>
          <X aria-hidden />
        </button>
        {children}
      </div>
    </dialog>
  );
}

/** A card in a list that pops out into a larger one when clicked. */
export function PopCard({
  className,
  name,
  status,
  more,
  after,
  children,
}: {
  className: string;
  name: string;
  status?: string;
  /** Extra details, only shown while the card is popped out. */
  more?: ReactNode;
  /** Dialogs that belong to the card. */
  after?: ReactNode;
  /** Draws the card. The title is a button in the list, so that keyboards can open the card too. */
  children: (title: ReactNode) => ReactNode;
}) {
  const card = useRef<HTMLLIElement>(null);
  const [from, setFrom] = useState<DOMRect | null>(null);
  const open = () => setFrom(card.current!.getBoundingClientRect());

  const clicked = (e: MouseEvent<HTMLLIElement>) => {
    // Buttons, links and open dialogs inside the card keep their own clicks.
    const own = (e.target as Element).closest("button, a, input, select, dialog");
    if (own && e.currentTarget.contains(own)) return;
    // Selecting text, such as a phone number, is not a click.
    if (window.getSelection()?.isCollapsed === false) return;
    open();
  };

  return (
    <li ref={card} className={`${className} poppable`} data-status={status} onClick={clicked}>
      {children(
        <button type="button" className="card-open" aria-haspopup="dialog" onClick={open}>
          {name}
        </button>,
      )}
      {from && (
        <Popped name={name} from={from} onClose={() => setFrom(null)}>
          <div className={className} data-status={status}>
            {children(name)}
          </div>
          {more}
        </Popped>
      )}
      {after}
    </li>
  );
}
