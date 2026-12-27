/**
 * The home page chatbot's prepared answers, about emergencies, symptoms and using this website. They
 * cost nothing and never leave the browser. Everything else is a question for the hospital guide.
 */
export interface Reply {
  text: string;
  link?: { to: string; label: string };
}

const register = { to: "/register", label: "Create a patient account" };
const signIn = { to: "/login", label: "Sign in" };
const emergency: Reply = {
  text: "If this is an emergency, call 112 now or go to the nearest emergency department. This chat cannot get help for you.",
  link: { to: "tel:112", label: "Call 112" },
};

/** About the hospital itself, even if a word such as "appointment" is in the question too. */
const forGuide =
  /visiting|visitor|\bhours\b|opening time|(are you|when.*|hospital) open\b|parking|\badmi(t|ssion)|discharge|fasting|\bbring\b|prepare/i;

/** The first topic whose words appear in the question answers it. */
const topics: { words: RegExp; reply: Reply }[] = [
  {
    words:
      /emergency|ambulance|112|chest pain|heart attack|stroke|can'?t breathe|cannot breathe|breathing|unconscious|bleeding|poison|overdose|suicid|kill myself|\baccident\b/i,
    reply: emergency,
  },
  {
    words: /cancel|reschedul|change.*(visit|appointment|time)/i,
    reply: {
      text: "Sign in and open Appointments. You can cancel a visit there, then ask for a new time under Book.",
      link: signIn,
    },
  },
  {
    words: /\breports?\b|\blab\b|test result|\bx-?ray|\bscan|prescription.*(read|mean)/i,
    reply: {
      text: "Sign in and open the Assistant, then attach your report or prescription as a PDF or photo. It explains each result in English or Hindi. AI can misread documents, so check with your doctor.",
      link: signIn,
    },
  },
  {
    words: /\bpay|\bbills?\b|\bupi\b|\bcards?\b|\bcash\b|receipt|refund/i,
    reply: {
      text: "Your bills are listed under Payments once you sign in. You can pay by UPI or card online, or in cash at the front desk. Each payment has a receipt.",
      link: signIn,
    },
  },
  {
    words: /medicine|pharmac|tablet|drug|price|cost|prescription/i,
    reply: {
      text: "Once you sign in, Pharmacy shows your prescriptions and what they cost here. If another brand of the same medicine costs less, you see that too.",
      link: signIn,
    },
  },
  {
    words: /book|appointment|visit a|see a doctor|which doctor|doctor.*available/i,
    reply: {
      text: "Create a patient account, then choose a doctor, a date and a time, and say why you are coming. The doctor confirms or declines, and you get an email either way.",
      link: register,
    },
  },
  {
    words: /password|username|log ?in|sign ?in|staff|front desk/i,
    reply: {
      text: "Patients, doctors and front desk staff all sign in on the same page. If you cannot get in, ask the front desk for help.",
      link: signIn,
    },
  },
  {
    words: /register|sign ?up|account|\bjoin\b/i,
    reply: {
      text: "Creating an account takes two short steps: your details, then a username and password. You are signed in straight away.",
      link: register,
    },
  },
  {
    words: /\bpain|\bache|fever|cough|\brash|symptom|\bsick|headache|dose|pregnan|diabet|infection/i,
    reply: {
      text: "I cannot give medical advice. Book a visit so a doctor can help you. If it feels urgent, call 112.",
      link: register,
    },
  },
  {
    words: /^\s*(hi|hello|hey|namaste)\b/i,
    reply: { text: "Hello. Ask me about the hospital, or about booking, reports, medicines and payments." },
  },
];

export const suggestions = [
  "What are the visiting hours?",
  "How do I book a visit?",
  "Can someone explain my report?",
  "How can I pay?",
];

/** Returns nothing if the question is one for the hospital guide. */
export function answer(question: string): Reply | undefined {
  const reply = topics.find(({ words }) => words.test(question))?.reply;
  return reply !== emergency && forGuide.test(question) ? undefined : reply;
}

export const guideBusy: Reply = {
  text: "The hospital guide has had as many questions from visitors as it can take for now. Try again later, or sign in to ask it there.",
  link: signIn,
};
export const guideDown: Reply = {
  text: "The hospital guide is not available right now, so I cannot answer that. I can still help with booking, reports, medicines and payments.",
};
