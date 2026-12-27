import { useEffect, useRef, useState, type ReactNode } from "react";
import { ChevronLeft, ChevronRight, Pause, Play } from "lucide-react";

const SECONDS = 5;
const lessMotion = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;

/** Pictures that slide past by themselves. They can also be swiped, stepped through or stopped. */
export default function Carousel({
  slides,
  onChange,
}: {
  slides: { name: string; picture: ReactNode }[];
  onChange: (index: number) => void;
}) {
  const track = useRef<HTMLDivElement>(null);
  const [current, setCurrent] = useState(0);
  const [playing, setPlaying] = useState(() => !lessMotion());
  // Someone is pointing at the pictures or using their buttons.
  const [held, setHeld] = useState(false);

  const show = (index: number) => {
    const el = track.current;
    if (!el) return;
    const next = (index + slides.length) % slides.length;
    el.scrollTo({ left: next * el.clientWidth, behavior: lessMotion() ? "auto" : "smooth" });
  };

  useEffect(() => {
    if (!playing || held) return;
    const timer = setTimeout(() => !document.hidden && show(current + 1), SECONDS * 1000);
    // A hidden tab waits, and carries on when it is looked at again.
    const resume = () => !document.hidden && show(current + 1);
    document.addEventListener("visibilitychange", resume);
    return () => {
      clearTimeout(timer);
      document.removeEventListener("visibilitychange", resume);
    };
  }, [playing, held, current]);

  useEffect(() => onChange(current), [current, onChange]);

  return (
    <section
      className="carousel"
      aria-roledescription="carousel"
      aria-label="Around the hospital"
      onPointerEnter={(e) => e.pointerType === "mouse" && setHeld(true)}
      onPointerLeave={() => setHeld(false)}
      onFocus={(e) => e.target.matches(":focus-visible") && setHeld(true)}
      onBlur={() => setHeld(false)}
    >
      <div className="carousel-bar">
        <button type="button" aria-label="Previous picture" onClick={() => show(current - 1)}>
          <ChevronLeft aria-hidden />
        </button>
        <div className="carousel-dots">
          {slides.map(({ name }, i) => (
            <button
              key={name}
              type="button"
              aria-label={`Show ${name}`}
              aria-current={i === current || undefined}
              onClick={() => show(i)}
            />
          ))}
        </div>
        <button type="button" aria-label="Next picture" onClick={() => show(current + 1)}>
          <ChevronRight aria-hidden />
        </button>
        <button
          type="button"
          aria-label={playing ? "Stop the pictures" : "Play the pictures"}
          onClick={() => setPlaying(!playing)}
        >
          {playing ? <Pause aria-hidden /> : <Play aria-hidden />}
        </button>
      </div>
      <div
        ref={track}
        className="carousel-track"
        tabIndex={-1}
        onScroll={(e) => {
          const { scrollLeft, clientWidth } = e.currentTarget;
          setCurrent(Math.round(scrollLeft / clientWidth));
        }}
      >
        {slides.map(({ name, picture }, i) => (
          <div key={name} aria-hidden={i !== current}>
            {picture}
          </div>
        ))}
      </div>
    </section>
  );
}
