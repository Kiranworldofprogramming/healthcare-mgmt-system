import { useState } from "react";
import { Pill, Stethoscope } from "lucide-react";
import { api } from "../api";
import { useUser } from "../auth";
import { formValues } from "../forms";
import { dateAndTime, fullName, money } from "../format";
import { useAction, useLoad } from "../hooks";
import { Details, PopCard } from "../PopCard";
import { openRazorpay } from "../razorpay";
import type { Bill, Checkout, OnlineMethod, PaymentMethod } from "../types";
import { ConfirmDialog, Dialog, ErrorNote, Field, Loaded, useToast } from "../ui";
import { matches } from "./People";

const methodLabels: Record<PaymentMethod, string> = { UPI: "UPI", CARD: "Card", CASH: "Cash" };

/** Who the bill is about, such as "Asha Rao with Dr. Meera Shah". */
const peopleOn = (bill: Bill) =>
  bill.doctorName ? `${bill.patientName} with Dr. ${bill.doctorName}` : bill.patientName;

const statusLabels: Record<Bill["status"], string> = {
  PENDING: "To pay",
  PAID: "Paid",
  CANCELLED: "Cancelled",
};

function NewBillDialog({ bills, onSaved, onClose }: {
  bills: Bill[];
  onSaved: () => void;
  onClose: () => void;
}) {
  const state = useLoad(api.allAppointments);
  const { busy, error, run } = useAction();
  const billed = new Set(bills.filter((b) => b.status !== "CANCELLED").map((b) => b.appointmentId));

  return (
    <Dialog title="Create bill" onClose={onClose}>
      <Loaded {...state}>
        {(all) => {
          const open = all
            .filter((a) => (a.status === "CONFIRMED" || a.status === "COMPLETED") && !billed.has(a.id))
            .reverse();
          if (open.length === 0) {
            return (
              <p className="empty">
                Every confirmed or completed appointment already has a bill.
              </p>
            );
          }
          return (
            <form
              onSubmit={(e) => {
                const value = formValues(e);
                void run(async () => {
                  const appointment = open.find((a) => a.id === value("appointmentId"));
                  if (!appointment) throw new Error("Choose an appointment.");
                  await api.createBill(appointment, {
                    description: value("description"),
                    amount: Math.round(Number(value("amount")) * 100),
                  });
                  onSaved();
                });
              }}
            >
              <div className="field">
                <label htmlFor="bill-appointment">Appointment</label>
                <select id="bill-appointment" name="appointmentId" required defaultValue="">
                  <option value="" disabled>
                    Choose an appointment
                  </option>
                  {open.map((a) => (
                    <option key={a.id} value={a.id}>
                      {fullName(a.patient)} with Dr. {fullName(a.doctor)},{" "}
                      {dateAndTime(a.appointmentTime)}
                    </option>
                  ))}
                </select>
              </div>
              <div className="pair">
                <Field
                  label="For"
                  name="description"
                  maxLength={100}
                  defaultValue="Consultation fee"
                />
                <Field
                  label="Amount in rupees"
                  name="amount"
                  type="number"
                  inputMode="decimal"
                  min={1}
                  max={500000}
                  step={0.01}
                />
              </div>
              <ErrorNote>{error}</ErrorNote>
              <div className="actions">
                <button className="button primary" disabled={busy}>
                  Create bill
                </button>
              </div>
            </form>
          );
        }}
      </Loaded>
    </Dialog>
  );
}

function PayDialog({ bill, atFrontDesk, onPaid, onOnline, onClose }: {
  bill: Bill;
  atFrontDesk: boolean;
  onPaid: () => void;
  onOnline: (checkout: Checkout, method: OnlineMethod) => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  const [method, setMethod] = useState<PaymentMethod>(atFrontDesk ? "CASH" : "UPI");
  const hints: Record<PaymentMethod, string> = {
    UPI: "Google Pay, PhonePe, Paytm or any UPI app",
    CARD: "Debit or credit card",
    CASH: atFrontDesk ? "Take the full amount from the patient" : "Pay at the front desk",
  };

  const pay = () =>
    run(async () => {
      if (method === "CASH") {
        await api.recordCash(bill.id);
        onPaid();
        return;
      }
      const checkout = await api.checkout(bill.id, method);
      if (checkout.bill.status === "PAID") onPaid();
      else onOnline(checkout, method);
    });

  return (
    <Dialog title={atFrontDesk ? "Take payment" : "Pay bill"} onClose={onClose}>
      <p className="amount-due">
        <strong>{money(bill.amount)}</strong> {bill.description}, {peopleOn(bill)}
      </p>
      <fieldset className="choices">
        <legend>{atFrontDesk ? "Payment method" : "How do you want to pay?"}</legend>
        {(atFrontDesk
          ? (["CASH", "UPI", "CARD"] as const)
          : (["UPI", "CARD", "CASH"] as const)
        ).map((m) => (
          <label key={m}>
            <input type="radio" name="method" checked={m === method} onChange={() => setMethod(m)} />
            <span>
              <strong>{methodLabels[m]}</strong>
              {hints[m]}
            </span>
          </label>
        ))}
      </fieldset>
      <ErrorNote>{error}</ErrorNote>
      {method === "CASH" && !atFrontDesk ? (
        <p className="after-choices">
          Bring {money(bill.amount)} to the front desk. Your bill shows as paid once they record it.
        </p>
      ) : (
        <div className="actions">
          <button className="button primary" disabled={busy} onClick={pay}>
            {method === "CASH"
              ? `Record ${money(bill.amount)} in cash`
              : `Pay ${money(bill.amount)} with ${methodLabels[method]}`}
          </button>
        </div>
      )}
    </Dialog>
  );
}

/** Stands in for the real checkout while payment-service runs in demo mode. */
function DemoCheckout({ bill, method, onPaid, onClose }: {
  bill: Bill;
  method: OnlineMethod;
  onPaid: () => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  return (
    <Dialog title={`Test ${methodLabels[method]} payment`} onClose={onClose}>
      <p>
        Payments are in test mode, so no money moves. With Razorpay turned on, its secure{" "}
        {methodLabels[method]} page opens here.
      </p>
      <ErrorNote>{error}</ErrorNote>
      <div className="actions">
        <button
          className="button primary"
          disabled={busy}
          onClick={() =>
            run(async () => {
              await api.payDemo(bill.id);
              onPaid();
            })
          }
        >
          Complete test payment
        </button>
        <button className="button" onClick={onClose}>
          Don't pay
        </button>
      </div>
    </Dialog>
  );
}

function ReceiptDialog({ bill, onClose }: { bill: Bill; onClose: () => void }) {
  const rows: [string, string | null][] = [
    ["Receipt number", bill.receiptNumber],
    ["Paid on", bill.paidAt && dateAndTime(bill.paidAt)],
    ["Paid by", bill.method && methodLabels[bill.method]],
    ["Payment reference", bill.reference],
    ["Patient", bill.patientName],
    ["Doctor", bill.doctorName && `Dr. ${bill.doctorName}`],
    ["Appointment", bill.appointmentTime && dateAndTime(bill.appointmentTime)],
    ["For", bill.description],
  ];
  return (
    <Dialog title="Receipt" className="receipt" onClose={onClose}>
      {bill.test && <p className="test-note">Test payment. No money was taken.</p>}
      <p className="amount-due">
        <strong>{money(bill.amount)}</strong> paid to Smart Healthcare
      </p>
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
      <div className="actions">
        <button className="button primary" onClick={() => window.print()}>
          Print receipt
        </button>
      </div>
    </Dialog>
  );
}

const totalLabels = { PENDING: "To pay in total", PAID: "Paid in total" };

type Open =
  | { kind: "new" }
  | { kind: "pay" | "receipt" | "cancel"; bill: Bill }
  | { kind: "demo"; bill: Bill; method: OnlineMethod }
  | null;

const wait = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

export default function Payments() {
  const isAdmin = useUser().role === "ROLE_ADMIN";
  const toast = useToast();
  const state = useLoad(api.bills);
  const online = useAction();
  const [view, setView] = useState<Bill["status"]>("PENDING");
  const [search, setSearch] = useState("");
  const [open, setOpen] = useState<Open>(null);
  const close = () => setOpen(null);
  const done = (message: string) => {
    close();
    toast(message);
    state.reload();
  };

  const payOnline = (checkout: Checkout, method: OnlineMethod) => {
    if (checkout.mode === "demo") {
      setOpen({ kind: "demo", bill: checkout.bill, method });
      return;
    }
    close(); // An open dialog would cover Razorpay's window.
    void online.run(async () => {
      await openRazorpay(checkout, method);
      // The result can take a moment to reach Razorpay's records.
      for (const delay of [0, 1500, 3000]) {
        await wait(delay);
        if ((await api.confirmPayment(checkout.bill.id)).status === "PAID") {
          done("Payment received");
          return;
        }
      }
      state.reload();
      throw new Error(
        "No payment has arrived for this bill. If money left your account, wait a few minutes and reload this page before paying again.",
      );
    });
  };

  return (
    <div className="directory">
      <div className="page-head">
        <h1>Payments</h1>
        {isAdmin && state.data && (
          <button className="button primary" onClick={() => setOpen({ kind: "new" })}>
            Create bill
          </button>
        )}
      </div>
      {online.busy && (
        <p className="loading" role="status">
          Waiting for the payment…
        </p>
      )}
      <ErrorNote>{online.error}</ErrorNote>
      <Loaded {...state}>
        {(all) => {
          const found = all.filter((b) =>
            matches(
              search,
              b.patientName,
              b.doctorName ? `Dr. ${b.doctorName}` : "",
              b.description,
              b.receiptNumber ?? "",
            ),
          );
          const shown = found.filter((b) => b.status === view);
          const total = shown.reduce((sum, b) => sum + (b.test ? 0 : b.amount), 0);
          return (
            <>
              {isAdmin && all.length > 0 && (
                <input
                  className="search"
                  type="search"
                  placeholder="Search by patient, doctor or receipt"
                  aria-label="Search by patient, doctor or receipt"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                />
              )}
              <div className="filters" role="group" aria-label="Show">
                {(["PENDING", "PAID", "CANCELLED"] as const).map((s) => (
                  <button key={s} aria-pressed={s === view} onClick={() => setView(s)}>
                    {statusLabels[s]}{" "}
                    <span className="count">{found.filter((b) => b.status === s).length}</span>
                  </button>
                ))}
              </div>
              {shown.length === 0 && search.trim() ? (
                <div className="empty">
                  <p>No bill matches here.</p>
                  <button className="text-button" onClick={() => setSearch("")}>
                    Clear search
                  </button>
                </div>
              ) : shown.length === 0 ? (
                <p className="empty">
                  {view === "PENDING"
                    ? "Nothing to pay."
                    : `No ${statusLabels[view].toLowerCase()} bills.`}
                </p>
              ) : (
                <>
                  {view !== "CANCELLED" && (
                    <p className="bill-total">
                      {totalLabels[view]} <strong>{money(total)}</strong>
                      {shown.some((b) => b.test) && " without test payments"}
                    </p>
                  )}
                  <ul className="bills">
                    {shown.map((b) => (
                      <PopCard
                        key={b.id}
                        className="entry"
                        status={b.status}
                        name={isAdmin ? b.patientName : b.description}
                        more={
                          <Details
                            rows={[
                              ["Status", statusLabels[b.status]],
                              ["Patient", b.patientName],
                              ["For", b.description],
                              ["Billed on", dateAndTime(b.createdAt)],
                              ["Receipt number", b.receiptNumber],
                              ["Payment reference", b.reference],
                            ]}
                          />
                        }
                      >
                        {(title) => (
                          <>
                            <span className="entry-tile">
                              {b.saleId ? <Pill aria-hidden /> : <Stethoscope aria-hidden />}
                            </span>
                            <div className="entry-body">
                              <h2>{title}</h2>
                              <p className="entry-who">
                                {[isAdmin && b.description, b.doctorName && `Dr. ${b.doctorName}`]
                                  .filter(Boolean)
                                  .join(", ")}
                              </p>
                              <p className="entry-who">
                                {b.appointmentTime ? "Visit on" : "Billed on"}{" "}
                                {dateAndTime(b.appointmentTime ?? b.createdAt)}
                              </p>
                              {b.status === "PAID" && b.method && b.paidAt && (
                                <p className="entry-who">
                                  Paid by {methodLabels[b.method]} on {dateAndTime(b.paidAt)}
                                </p>
                              )}
                              {b.test && <p className="test-note">Test payment. No money was taken.</p>}
                              {b.refundDue && (
                                <p className="error-note">
                                  An online payment also arrived for this bill.{" "}
                                  {isAdmin
                                    ? `Refund ${b.reference} in the Razorpay dashboard.`
                                    : "Ask the front desk for a refund."}
                                </p>
                              )}
                            </div>
                            <div className="entry-side">
                              <p className="bill-amount">{money(b.amount)}</p>
                              {b.status !== "CANCELLED" && (
                                <div className="entry-actions">
                                  {b.status === "PENDING" && (
                                    <button
                                      className="button primary"
                                      disabled={online.busy}
                                      onClick={() => setOpen({ kind: "pay", bill: b })}
                                    >
                                      {isAdmin ? "Take payment" : "Pay"}
                                    </button>
                                  )}
                                  {b.status === "PENDING" && isAdmin && (
                                    <button
                                      className="text-button"
                                      onClick={() => setOpen({ kind: "cancel", bill: b })}
                                    >
                                      Cancel bill
                                    </button>
                                  )}
                                  {b.status === "PAID" && (
                                    <button
                                      className="button"
                                      onClick={() => setOpen({ kind: "receipt", bill: b })}
                                    >
                                      Receipt
                                    </button>
                                  )}
                                </div>
                              )}
                            </div>
                          </>
                        )}
                      </PopCard>
                    ))}
                  </ul>
                </>
              )}
              {open?.kind === "new" && (
                <NewBillDialog bills={all} onSaved={() => done("Bill created")} onClose={close} />
              )}
            </>
          );
        }}
      </Loaded>

      {open?.kind === "pay" && (
        <PayDialog
          bill={open.bill}
          atFrontDesk={isAdmin}
          onPaid={() => done("Payment recorded")}
          onOnline={payOnline}
          onClose={close}
        />
      )}
      {open?.kind === "demo" && (
        <DemoCheckout
          bill={open.bill}
          method={open.method}
          onPaid={() => done("Test payment completed")}
          onClose={close}
        />
      )}
      {open?.kind === "receipt" && <ReceiptDialog bill={open.bill} onClose={close} />}
      {open?.kind === "cancel" && (
        <ConfirmDialog
          title="Cancel this bill?"
          confirmLabel="Cancel bill"
          cancelLabel="Keep bill"
          onClose={close}
          onConfirm={async () => {
            await api.cancelBill(open.bill.id);
            done("Bill cancelled");
          }}
        >
          {money(open.bill.amount)} for {open.bill.patientName}.{" "}
          {open.bill.saleId
            ? "The medicines stay set aside. To put them back, cancel the order in Pharmacy instead."
            : "You can create a new bill for the same appointment afterwards."}
        </ConfirmDialog>
      )}
    </div>
  );
}
