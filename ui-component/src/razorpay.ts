import type { Checkout, OnlineMethod } from "./types";
import { getTheme } from "./theme";

// Razorpay's checkout must be loaded from their address. It collects the card or UPI details itself,
// so they never pass through this app.
const SCRIPT = "https://checkout.razorpay.com/v1/checkout.js";

interface RazorpayOptions {
  key: string;
  order_id: string;
  amount: number;
  currency: string;
  name: string;
  description: string;
  prefill: { name: string };
  config: unknown;
  theme: { color: string };
  handler: () => void;
  modal: { ondismiss: () => void };
}

declare global {
  interface Window {
    Razorpay?: new (options: RazorpayOptions) => { open: () => void };
  }
}

let loading: Promise<void> | null = null;

function loadScript() {
  loading ??= new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = SCRIPT;
    script.onload = () => resolve();
    script.onerror = () => {
      loading = null;
      script.remove();
      reject(new Error("The payment page could not be loaded. Check your connection and try again."));
    };
    document.head.append(script);
  });
  return loading;
}

/** Opens the checkout and waits until the customer pays or closes it. */
export async function openRazorpay({ publicKey, orderId, bill }: Checkout, method: OnlineMethod) {
  await loadScript();
  const { Razorpay } = window;
  if (!Razorpay || !publicKey || !orderId) {
    throw new Error("The payment page could not be opened. Try again.");
  }
  await new Promise<void>((resolve) => {
    new Razorpay({
      key: publicKey,
      order_id: orderId,
      amount: bill.amount,
      currency: bill.currency,
      name: "Smart Healthcare",
      description: bill.description,
      prefill: { name: bill.patientName },
      config: {
        display: {
          blocks: {
            chosen: {
              name: method === "UPI" ? "Pay with UPI" : "Pay with card",
              instruments: [{ method: method.toLowerCase() }],
            },
          },
          sequence: ["block.chosen"],
          preferences: { show_default_blocks: false },
        },
      },
      theme: { color: getTheme().color },
      // Either way, the caller asks the server what really happened.
      handler: () => resolve(),
      modal: { ondismiss: () => resolve() },
    }).open();
  });
}
