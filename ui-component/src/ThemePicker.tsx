import { Check, Monitor, Moon, Sun } from "lucide-react";
import { colors, setTheme, useTheme, type Mode } from "./theme";

const modes: { value: Mode; label: string; icon: typeof Sun }[] = [
  { value: "system", label: "Same as this device", icon: Monitor },
  { value: "light", label: "Light", icon: Sun },
  { value: "dark", label: "Dark", icon: Moon },
];

function ModeSwitch() {
  const { mode } = useTheme();
  return (
    <div className="modes" role="group" aria-label="Light or dark">
      {modes.map(({ value, label, icon: Icon }) => (
        <button
          key={value}
          type="button"
          aria-label={label}
          title={label}
          aria-pressed={mode === value}
          onClick={() => setTheme({ mode: value })}
        >
          <Icon aria-hidden />
        </button>
      ))}
    </div>
  );
}

/** Lets anyone choose the app's one colour, and a light or dark look. */
export default function ThemePicker() {
  const { color } = useTheme();
  const isOwn = !colors.some((c) => c.value === color);
  return (
    <div className="theme">
      <ModeSwitch />
      <button type="button" className="theme-open" popoverTarget="theme-panel" aria-label="Colour">
        <span className="theme-dot" aria-hidden />
        <span className="theme-word" aria-hidden>
          Colour
        </span>
      </button>
      <div id="theme-panel" className="header-panel theme-panel" popover="auto">
        <h2>Choose a colour</h2>
        <div className="swatches" role="group" aria-label="Colour">
          {colors.map(({ name, value }) => (
            <button
              key={value}
              type="button"
              aria-pressed={color === value}
              onClick={() => setTheme({ color: value })}
            >
              <span style={{ background: value }}>{color === value && <Check aria-hidden />}</span>
              {name}
            </button>
          ))}
        </div>
        <label className="theme-own">
          <input type="color" value={color} onChange={(e) => setTheme({ color: e.target.value })} />
          {isOwn ? "Your own colour" : "Pick your own"}
        </label>
        {/* Shown here where the header has no room for it */}
        <ModeSwitch />
      </div>
    </div>
  );
}
