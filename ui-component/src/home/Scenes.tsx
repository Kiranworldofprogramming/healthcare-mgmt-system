import type { ReactNode } from "react";

// Every scene stands on the floor at y = 300, like the corridor, so they pass by as one hallway.

type Point = [x: number, y: number];

/** Someone standing, seen from the front. Hands are relative to the point between the feet. */
function Person({
  x,
  skin,
  hair,
  longHair = false,
  top,
  trousers = "var(--board)",
  coat = false,
  left = [-34, -78],
  right = [34, -78],
}: {
  x: number;
  skin: string;
  hair: string;
  longHair?: boolean;
  top: string;
  trousers?: string;
  coat?: boolean;
  left?: Point;
  right?: Point;
}) {
  const sleeve = coat ? "var(--paper)" : top;
  const arm = ([hx, hy]: Point, side: 1 | -1) => (
    <>
      <path
        d={`M${side * 25} -138Q${side * 40} ${(hy - 138) / 2 + 12} ${hx} ${hy}`}
        fill="none"
        stroke={sleeve}
        strokeWidth="14"
        strokeLinecap="round"
      />
      <circle cx={hx} cy={hy} r="7.5" fill={skin} />
    </>
  );
  return (
    <g transform={`translate(${x} 300)`}>
      {longHair && <path d="M-22 -184q0 -24 22 -24t22 24v34q0 8 -8 8h-28q-8 0 -8 -8z" fill={hair} />}
      <path d="M-20 -82H20L17 -5H4L0 -66L-4 -5H-17z" fill={trousers} />
      <path d="M-22 0q0 -8 9 -8h9v8zM22 0q0 -8 -9 -8h-9v8z" fill="#1c1d26" />
      <path d="M-7 -170h14v22h-14z" fill={skin} />
      <path d="M-31 -134q1 -16 16 -17l8 -1q7 8 14 0l8 1q15 1 16 17l-6 60h-50z" fill={top} />
      {coat && (
        <path
          d="M-31 -134q1 -16 16 -17l5 -1L-3 -100V-48H-29L-26 -84zM31 -134q-1 -16 -16 -17l-5 -1L3 -100V-48H29L26 -84z"
          fill="var(--paper)"
          stroke="var(--wall-shade)"
        />
      )}
      {arm(left, -1)}
      {arm(right, 1)}
      <circle cy="-184" r="19" fill={skin} />
      <path d="M-20 -182q-3 -25 20 -25t20 25q-5 -10 -13 -13q-14 5 -27 13z" fill={hair} />
      <path
        d="M-7 -176q7 7 14 0"
        fill="none"
        stroke="#1c1d26"
        strokeWidth="1.8"
        strokeLinecap="round"
      />
      <circle cx="-7" cy="-185" r="1.8" fill="#1c1d26" />
      <circle cx="7" cy="-185" r="1.8" fill="#1c1d26" />
    </g>
  );
}

function Scene({ label, children }: { label: string; children: ReactNode }) {
  return (
    <svg
      className="corridor"
      viewBox="0 0 640 300"
      preserveAspectRatio="xMidYMax"
      role="img"
      aria-label={label}
    >
      <path d="M24 300V30q0 -14 14 -14h564q14 0 14 14v270z" fill="var(--accent-soft)" />
      {children}
    </svg>
  );
}

const Cross = ({ x, y, size }: { x: number; y: number; size: number }) => (
  <path
    transform={`translate(${x} ${y}) scale(${size / 6})`}
    d="M2 0h2v2h2v2H4v2H2V4H0V2h2z"
    fill="var(--accent)"
  />
);

export function Appointment() {
  return (
    <Scene label="A doctor and a patient choosing a date on a wall calendar">
      <rect x="232" y="48" width="190" height="160" rx="10" fill="var(--paper)" />
      <path d="M232 84V58q0 -10 10 -10h170q10 0 10 10v26z" fill="var(--board)" />
      <path d="M270 38v22M384 38v22" stroke="var(--board-line)" strokeWidth="8" strokeLinecap="round" />
      {[0, 1, 2, 3].map((row) =>
        [0, 1, 2, 3, 4].map((col) => (
          <rect
            key={`${row}${col}`}
            x={248 + col * 33}
            y={96 + row * 27}
            width="25"
            height="19"
            rx="4"
            fill={row === 1 && col === 3 ? "var(--accent-mid)" : "var(--wall-shade)"}
          />
        )),
      )}
      <path
        d="m352 132 5 5 9 -10"
        fill="none"
        stroke="var(--paper)"
        strokeWidth="3.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="544" cy="78" r="28" fill="var(--paper)" stroke="var(--board)" strokeWidth="6" />
      <path d="M544 62v16l11 8" fill="none" stroke="var(--board)" strokeWidth="4" strokeLinecap="round" />
      <Person
        x={168}
        skin="#8d5a3b"
        hair="#1f1a1a"
        longHair
        top="var(--accent-mid)"
        coat
        right={[76, -152]}
      />
      <Person x={486} skin="#e0ac7e" hair="#4a2f20" top="var(--accent)" left={[-50, -128]} />
      <path d="M70 262h52l-6 38H76z" fill="var(--board)" />
      <path d="M96 262q-34 -20 -30 -62q28 16 30 62zM96 262q30 -24 24 -72q-28 22 -24 72z" fill="var(--accent-mid)" />
    </Scene>
  );
}

export function Report() {
  return (
    <Scene label="A patient reading a lab report with each result explained beside it">
      <g transform="rotate(-3 250 160)">
        <rect x="160" y="40" width="172" height="220" rx="10" fill="var(--paper)" />
        <Cross x={176} y={56} size={24} />
        <path d="M212 62h84M212 76h52" stroke="var(--wall-shade)" strokeWidth="7" strokeLinecap="round" />
        {[0, 1, 2, 3].map((row) => (
          <g key={row} transform={`translate(176 ${106 + row * 36})`}>
            {row === 1 && <rect x="-8" y="-12" width="156" height="32" rx="6" fill="var(--accent-soft)" />}
            <path d="M0 0h54" stroke="var(--board)" strokeWidth="6" strokeLinecap="round" />
            <path d="M0 12h140" stroke="var(--wall-shade)" strokeWidth="5" strokeLinecap="round" />
            <circle
              cx={[78, 24, 92, 66][row]}
              cy="12"
              r="6.5"
              fill={row === 1 ? "var(--accent)" : "var(--accent-mid)"}
            />
          </g>
        ))}
      </g>
      <g transform="translate(60 -14) scale(.82)">
        <path
          d="M356 56h196q12 0 12 12v58q0 12 -12 12h-14l-6 18l-20 -18H356q-12 0 -12 -12V68q0 -12 12 -12z"
          fill="var(--board)"
        />
        <path d="M364 80h172M364 97h150M364 114h96" stroke="var(--board-line)" strokeWidth="6" strokeLinecap="round" />
      </g>
      <Person x={548} skin="#c98d62" hair="#2b1d18" longHair top="var(--accent)" left={[-22, -108]} right={[22, -108]} />
      <path d="M520 176h56v38h-56z" fill="var(--paper)" stroke="var(--board)" strokeWidth="4" />
      <path d="M532 190h32M532 201h20" stroke="var(--accent-mid)" strokeWidth="4" strokeLinecap="round" />
      <path d="M66 236h64v8H66zM72 244h8v56h-8zM116 244h8v56h-8z" fill="var(--board)" />
      <path d="M80 206h36v30H80z" fill="var(--accent-mid)" />
      <path d="M116 212h8q8 0 8 9t-8 9h-8" fill="none" stroke="var(--accent-mid)" strokeWidth="5" />
    </Scene>
  );
}

export function Pharmacy() {
  // Width, height and colour of what stands on each shelf
  const shelves = [
    ["22 34 accent-mid", "22 34 accent-mid", "34 26 board-line", "18 40 accent", "30 30 paper", "26 36 accent-mid", "34 22 board-line", "20 38 accent"],
    ["34 24 board-line", "18 38 accent", "26 32 paper", "26 32 paper", "20 40 accent-mid", "36 26 accent", "22 34 board-line", "24 34 accent-mid"],
  ];
  return (
    <Scene label="A pharmacist handing medicine over the counter in front of full shelves">
      <rect x="52" y="44" width="330" height="150" rx="8" fill="var(--wall-shade)" />
      {shelves.map((shelf, row) => (
        <g key={row}>
          {shelf.map((item, i) => {
            const [w, h, color] = item.split(" ");
            const y = 108 + row * 68 - Number(h);
            return (
              <g key={i}>
                <rect x={66 + i * 39} y={y} width={w} height={h} rx="4" fill={`var(--${color})`} />
                <rect x={66 + i * 39} y={y + 9} width={w} height="6" fill="var(--surface)" opacity=".6" />
              </g>
            );
          })}
          <path d={`M52 ${108 + row * 68}h330v8H52z`} fill="var(--board)" />
        </g>
      ))}
      <rect x="528" y="42" width="70" height="76" rx="14" fill="var(--paper)" />
      <Cross x={541} y={58} size={44} />
      <Person
        x={236}
        skin="#e8bd95"
        hair="#6b3f22"
        top="var(--accent)"
        coat
        left={[-40, -96]}
        right={[82, -112]}
      />
      <Person x={496} skin="#6f452e" hair="#17110f" top="var(--accent-mid)" left={[-92, -110]} />
      <path d="M334 160h52v34h-52z" fill="var(--paper)" stroke="var(--board)" strokeWidth="3" />
      <Cross x={351} y={168} size={18} />
      <path d="M52 206h374v94H52z" fill="var(--board)" />
      <path d="M44 196h390v14H44z" fill="var(--board-line)" />
      <path d="M72 228h94v54H72zM186 228h94v54h-94zM300 228h94v54h-94z" fill="#fff" opacity=".08" />
    </Scene>
  );
}

export function Payment() {
  return (
    <Scene label="A patient paying a bill by phone at the front desk">
      <rect x="66" y="50" width="128" height="86" rx="10" fill="var(--paper)" />
      <path d="M84 74h66M84 92h92M84 110h44" stroke="var(--wall-shade)" strokeWidth="7" strokeLinecap="round" />
      <circle cx="168" cy="114" r="15" fill="var(--accent-mid)" />
      <path
        d="m161 114 5 5 9 -10"
        fill="none"
        stroke="var(--paper)"
        strokeWidth="3.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <Person
        x={250}
        skin="#b87a50"
        hair="#1f1a1a"
        longHair
        top="var(--accent-mid)"
        left={[-44, -98]}
        right={[48, -98]}
      />
      <path d="M96 206h270v94H96z" fill="var(--board)" />
      <path d="M88 196h286v14H88z" fill="var(--board-line)" />
      <path d="M118 228h226v54H118z" fill="#fff" opacity=".08" />
      <path d="M128 142h72v44h-72zM158 186h12v10h-12z" fill="var(--board)" />
      <path d="M134 148h60v32h-60z" fill="var(--accent-mid)" />
      <path d="M306 164h38l6 32h-50z" fill="#1c1d26" />
      <path d="M312 169h26l2 11h-30z" fill="var(--board-line)" />
      <path d="M312 140h26v24h-26z" fill="var(--paper)" />
      <path d="M317 148h16M317 155h10" stroke="var(--accent-mid)" strokeWidth="3" strokeLinecap="round" />
      <Person x={446} skin="#e8bd95" hair="#8a8f98" top="var(--accent)" left={[-66, -132]} />
      <rect x="368" y="146" width="20" height="36" rx="4" fill="#1c1d26" />
      <rect x="371" y="150" width="14" height="25" rx="1.5" fill="var(--board-line)" />
      <g fill="none" stroke="var(--accent)" strokeWidth="4" strokeLinecap="round">
        <path d="M358 156q-6 8 0 16M349 150q-11 14 0 28" />
      </g>
      <rect x="506" y="46" width="76" height="76" rx="38" fill="var(--board)" />
      <path
        d="M529 66h30M529 78h30M536 66q18 0 18 12t-18 12h-6l20 18"
        fill="none"
        stroke="var(--board-line)"
        strokeWidth="5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path d="M530 262h48l-6 38h-36z" fill="var(--paper)" />
      <path d="M554 262q-32 -18 -28 -58q26 14 28 58zM554 262q28 -22 22 -68q-26 20 -22 68z" fill="var(--accent-mid)" />
    </Scene>
  );
}
