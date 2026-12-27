import { useSyncExternalStore } from "react";

/**
 * The colour and the light or dark look a person chose, kept in this browser.
 * styles.css works out every shade from --pick. index.html applies the choice before the first paint.
 */
export type Mode = "system" | "light" | "dark";
type Theme = { color: string; mode: Mode };

export const colors = [
  { name: "Blue", value: "#0369a1" },
  { name: "Teal", value: "#0f766e" },
  { name: "Green", value: "#15803d" },
  { name: "Orange", value: "#c2410c" },
  { name: "Pink", value: "#be185d" },
  { name: "Purple", value: "#7e22ce" },
  { name: "Indigo", value: "#4338ca" },
  { name: "Slate", value: "#475569" },
];

const KEY = "hospital-theme";
const listeners = new Set<() => void>();
let theme = read();

function read(): Theme {
  let saved: Partial<Theme> = {};
  try {
    saved = JSON.parse(localStorage.getItem(KEY) ?? "{}") ?? {};
  } catch {
    // Storage is blocked or its content is broken, so start with the usual look.
  }
  return {
    color: /^#[0-9a-f]{6}$/i.test(saved.color ?? "") ? saved.color! : colors[0].value,
    mode: saved.mode === "light" || saved.mode === "dark" ? saved.mode : "system",
  };
}

function apply() {
  const root = document.documentElement;
  root.style.setProperty("--pick", theme.color);
  root.dataset.mode = theme.mode;
  const icon = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32"><rect width="32" height="32" rx="8" fill="${theme.color}"/><path d="M13 7h6v6h6v6h-6v6h-6v-6H7v-6h6z" fill="#fff"/></svg>`;
  document
    .querySelector('link[rel="icon"]')
    ?.setAttribute("href", `data:image/svg+xml,${encodeURIComponent(icon)}`);
  listeners.forEach((listener) => listener());
}

export function setTheme(change: Partial<Theme>) {
  theme = { ...theme, ...change };
  try {
    localStorage.setItem(KEY, JSON.stringify(theme));
  } catch {
    // The choice still lasts until the page is closed.
  }
  apply();
}

export const getTheme = () => theme;

export const useTheme = () =>
  useSyncExternalStore((listener) => {
    listeners.add(listener);
    return () => listeners.delete(listener);
  }, getTheme);

// Follow a choice made in another tab.
window.addEventListener("storage", (e) => {
  if (e.key !== KEY && e.key !== null) return;
  theme = read();
  apply();
});
apply();
