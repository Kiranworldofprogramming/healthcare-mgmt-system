import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import type { IconDefinition } from "@fortawesome/fontawesome-svg-core";

interface IconButtonProps {
  icon: IconDefinition;
  label: string;
  onClick: () => void;
}

export default function IconButton({ icon, label, onClick }: IconButtonProps) {
  return (
    <button
      type="button"
      className="bg-transparent border-0 p-1"
      title={label}
      aria-label={label}
      onClick={onClick}
    >
      <FontAwesomeIcon icon={icon} className="mx-1" />
    </button>
  );
}
