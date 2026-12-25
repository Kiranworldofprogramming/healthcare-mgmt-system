/** Waiting chairs, ward doors and a plant, standing on the floor of the next section. */
export default function Corridor() {
  return (
    <svg className="corridor" viewBox="0 0 640 300" preserveAspectRatio="xMidYMax" aria-hidden="true">
      <defs>
        <linearGradient id="corridor-glass" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#cfe0f7" />
          <stop offset="1" stopColor="#7f9fd0" />
        </linearGradient>
      </defs>

      {/* Shadows on the wall */}
      <g fill="#eab020">
        <path d="M262 26h306v274H262z" />
        <path d="M30 168h178v66H30zM590 190c30-40 50-20 46 20l-10 90h-34z" />
      </g>

      {/* Chairs */}
      <path d="M40 246h10v54H40zM172 246h10v54h-10z" fill="#0d2347" />
      <path d="M16 240h190v9H16z" fill="#0d2347" />
      {[16, 81, 146].map((x) => (
        <g key={x} transform={`translate(${x} 150)`}>
          <path d="M6 10Q6 0 16 0h28q10 0 10 10l-3 66H9z" fill="#2a4a80" />
          <path d="M6 10Q6 0 16 0h6l-5 76H9z" fill="#456aa8" />
          <path d="M1 76h58q3 0 2 5l-2 9H3l-3-9q0-5 1-5z" fill="#14305f" />
        </g>
      ))}

      {/* Doors */}
      <path d="M244 14h312v286H244z" fill="#14305f" />
      {[256, 402].map((x) => (
        <g key={x} transform={`translate(${x} 26)`}>
          <path d="M0 0h142v274H0z" fill="#fff" />
          <path d="M0 0h6v274H0z" fill="#dde7f8" />
          <path d="M0 226h142v48H0z" fill="#b9c6da" />
          <path d="M0 226h142v4H0z" fill="#e6edf7" />
        </g>
      ))}
      {[304, 450].map((x) => (
        <g key={x} transform={`translate(${x} 54)`}>
          <rect width="46" height="106" rx="23" fill="#14305f" />
          <rect x="5" y="5" width="36" height="96" rx="18" fill="url(#corridor-glass)" />
          <path d="M9 62 37 26v14L9 76z" fill="#fff" opacity=".55" />
        </g>
      ))}
      <rect x="378" y="152" width="12" height="52" rx="3" fill="#7c889e" />
      <rect x="410" y="152" width="12" height="52" rx="3" fill="#7c889e" />

      {/* Plant */}
      <g fill="#17663f">
        <path d="M602 252c-6-50-30-66-32-92 24 8 38 40 38 92z" />
        <path d="M604 252c-4-60 2-96 12-118 14 30 8 80-4 118z" fill="#23824f" />
        <path d="M606 252c4-40 14-64 32-74 4 28-10 56-24 74z" />
      </g>
      <path d="M580 248h54l-7 52h-40z" fill="#fff" />
      <path d="M612 248h22l-7 52h-15z" fill="#dde7f8" />
    </svg>
  );
}
