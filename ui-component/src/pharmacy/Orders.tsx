import { useState } from "react";
import { ShoppingBag } from "lucide-react";
import { Link } from "react-router";
import { api } from "../api";
import { useUser } from "../auth";
import { formValues } from "../forms";
import { dateAndTime, fullName, money } from "../format";
import { useAction, useLoad } from "../hooks";
import { matches } from "../pages/People";
import { Details, PopCard } from "../PopCard";
import type { Bill, Sale } from "../types";
import { ConfirmDialog, Dialog, ErrorNote, Field, Loaded, useToast } from "../ui";
import { costOf, expiryLabel, packPrice, unitsOf } from "./pricing";
import MedicinePicker, { pickMedicine } from "./MedicinePicker";

const loadOrders = async () => {
  const [sales, bills] = await Promise.all([api.sales(), api.bills()]);
  return { sales, bills };
};
const loadForSale = async () => {
  const [patients, medicines] = await Promise.all([api.patients(), api.medicines()]);
  return { patients, medicines: medicines.filter((m) => m.active && !m.prescriptionOnly && m.available > 0) };
};

/** Sells medicines that need no prescription. */
function CounterSaleDialog({ onSaved, onClose }: { onSaved: (sale: Sale) => void; onClose: () => void }) {
  const state = useLoad(loadForSale);
  const { busy, error, run } = useAction();
  const [lines, setLines] = useState([{ key: 0, text: "", quantity: "" }]);
  const change = (key: number, changes: Partial<(typeof lines)[number]>) =>
    setLines((all) => all.map((line) => (line.key === key ? { ...line, ...changes } : line)));

  return (
    <Dialog title="Sell without a prescription" onClose={onClose}>
      <Loaded {...state}>
        {({ patients, medicines }) => {
          if (medicines.length === 0) {
            return <p className="empty">No medicine in stock can be sold without a prescription.</p>;
          }
          const total = lines.reduce(
            (sum, line) => sum + (costOf(pickMedicine(medicines, line.text), Number(line.quantity)) ?? 0),
            0,
          );
          return (
            <form
              onSubmit={(e) => {
                const value = formValues(e);
                void run(async () => {
                  const sold = lines.map((line) => {
                    const medicine = pickMedicine(medicines, line.text);
                    if (!medicine) throw new Error(`Choose "${line.text}" from the list.`);
                    return { medicineId: medicine.id, quantity: Number(line.quantity) };
                  });
                  onSaved(await api.sell({ patientId: value("patientId") }, sold));
                });
              }}
            >
              <div className="field">
                <label htmlFor="sale-patient">Patient</label>
                <select id="sale-patient" name="patientId" required defaultValue="">
                  <option value="" disabled>
                    Choose a patient
                  </option>
                  {patients.map((p) => (
                    <option key={p.id} value={p.id}>
                      {fullName(p)}, {p.phone}
                    </option>
                  ))}
                </select>
              </div>
              {lines.map((line, i) => {
                const medicine = pickMedicine(medicines, line.text);
                return (
                  <fieldset className="line" key={line.key}>
                    <legend>Medicine {i + 1}</legend>
                    <MedicinePicker
                      medicines={medicines}
                      text={line.text}
                      onText={(text) => change(line.key, { text })}
                    />
                    <Field
                      label="Quantity"
                      type="number"
                      min={1}
                      max={medicine?.available ?? 2000}
                      value={line.quantity}
                      onChange={(e) => change(line.key, { quantity: e.target.value })}
                      hint={
                        medicine &&
                        `${unitsOf(medicine, medicine.available)} in stock, ${packPrice(medicine)}`
                      }
                    />
                    {lines.length > 1 && (
                      <button
                        type="button"
                        className="text-button"
                        onClick={() => setLines((all) => all.filter((l) => l.key !== line.key))}
                      >
                        Remove medicine {i + 1}
                      </button>
                    )}
                  </fieldset>
                );
              })}
              <div>
                <button
                  type="button"
                  className="button"
                  onClick={() =>
                    setLines((all) => [...all, { key: all[all.length - 1].key + 1, text: "", quantity: "" }])
                  }
                >
                  Add another medicine
                </button>
              </div>
              <ErrorNote>{error}</ErrorNote>
              <div className="actions">
                <button className="button primary" disabled={busy}>
                  Set aside and bill{total > 0 && `, about ${money(total)}`}
                </button>
              </div>
            </form>
          );
        }}
      </Loaded>
    </Dialog>
  );
}

/** Lists each batch, as a pharmacy bill should. */
function ItemsDialog({ sale, bill, onClose }: { sale: Sale; bill?: Bill; onClose: () => void }) {
  return (
    <Dialog title="Medicine bill" className="receipt" onClose={onClose}>
      <p className="amount-due">
        <strong>{money(sale.total)}</strong>
        {bill?.status === "PAID" ? "Paid" : "Not paid yet"}. {sale.patientName}
        {sale.doctorName && `, prescribed by Dr. ${sale.doctorName}`}
      </p>
      {bill?.test && <p className="test-note">Test payment. No money was taken.</p>}
      <dl className="details">
        {sale.lines.map((line, i) => (
          <div key={i}>
            <dt>
              {line.quantity} x {line.medicine}
            </dt>
            <dd>
              {money(line.amount)}
              {line.portions.map((p) => (
                <p className="hint" key={p.batchNumber}>
                  {p.quantity} from batch {p.batchNumber}, expires {expiryLabel(p.expiry)}, MRP {money(p.mrp)}
                </p>
              ))}
            </dd>
          </div>
        ))}
        <div>
          <dt>Order</dt>
          <dd>
            {sale.id.slice(0, 8).toUpperCase()}, {dateAndTime(sale.createdAt)}
          </dd>
        </div>
        {bill?.receiptNumber && (
          <div>
            <dt>Receipt number</dt>
            <dd>{bill.receiptNumber}</dd>
          </div>
        )}
      </dl>
      <div className="actions">
        <button className="button primary" onClick={() => window.print()}>
          Print bill
        </button>
      </div>
    </Dialog>
  );
}

type Stage = "unbilled" | "unpaid" | "ready" | "collected" | "cancelled";
const stageLabels: Record<Stage, string> = {
  unbilled: "No bill yet",
  unpaid: "To pay",
  ready: "Ready to collect",
  collected: "Collected",
  cancelled: "Cancelled",
};

function stageOf(sale: Sale, bill?: Bill): Stage {
  if (sale.status === "CANCELLED") return "cancelled";
  if (sale.status === "HANDED_OVER") return "collected";
  if (!bill) return "unbilled";
  return bill.status === "PAID" ? "ready" : "unpaid";
}

type Open = { kind: "new" } | { kind: "items" | "cancel" | "handOver"; sale: Sale; bill?: Bill } | null;

export default function Orders() {
  const isAdmin = useUser().role === "ROLE_ADMIN";
  const toast = useToast();
  const state = useLoad(loadOrders);
  const billing = useAction();
  const [open, setOpen] = useState<Open>(null);
  const [search, setSearch] = useState("");
  const close = () => setOpen(null);
  const done = (message: string) => {
    close();
    toast(message);
    state.reload();
  };

  return (
    <>
      {isAdmin && (
        <div className="pharmacy-tools">
          <input
            className="search"
            type="search"
            placeholder="Search by patient, medicine or order"
            aria-label="Search by patient, medicine or order"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <button className="button primary" onClick={() => setOpen({ kind: "new" })}>
            Sell without a prescription
          </button>
        </div>
      )}
      <ErrorNote>{billing.error}</ErrorNote>
      <Loaded {...state}>
        {({ sales, bills }) => {
          const billOf = new Map(
            bills.filter((b) => b.saleId && b.status !== "CANCELLED").map((b) => [b.saleId, b]),
          );
          // What still needs something done comes first. Each part stays newest first.
          const shown = [
            ...sales.filter((s) => s.status === "RESERVED"),
            ...sales.filter((s) => s.status !== "RESERVED"),
          ].filter((s) =>
            matches(
              search,
              s.patientName,
              s.id.slice(0, 8),
              s.doctorName ? `Dr. ${s.doctorName}` : "",
              ...s.lines.map((line) => line.medicine),
            ),
          );
          if (shown.length === 0) {
            return (
              <p className="empty">
                {sales.length > 0 ? "No order matches." : "No medicine orders yet."}
              </p>
            );
          }
          return (
            <ul className="slips">
              {shown.map((s) => {
                const bill = billOf.get(s.id);
                const stage = stageOf(s, bill);
                return (
                  <PopCard
                    key={s.id}
                    className="card"
                    name={isAdmin ? s.patientName : `Order ${s.id.slice(0, 8).toUpperCase()}`}
                    more={
                      <Details
                        rows={[
                          ["Order", s.id.slice(0, 8).toUpperCase()],
                          ["Ordered on", dateAndTime(s.createdAt)],
                          ["Paid on", bill?.paidAt && dateAndTime(bill.paidAt)],
                          ["Receipt number", bill?.receiptNumber],
                          ["Collected on", s.handedOverAt && dateAndTime(s.handedOverAt)],
                        ]}
                      />
                    }
                  >
                    {(title) => (
                      <>
                        <div className="card-head">
                          <span className="avatar">
                            <ShoppingBag aria-hidden />
                          </span>
                          <div>
                            <h2>{title}</h2>
                            <p>
                              {s.doctorName ? `Dr. ${s.doctorName}` : "Without a prescription"},{" "}
                              {dateAndTime(s.createdAt)}
                            </p>
                          </div>
                          <span className="status" data-order={stage === "unbilled" ? "unpaid" : stage}>
                            {stageLabels[stage]}
                          </span>
                        </div>
                        <ul className="slip-items">
                          {s.lines.map((line, i) => (
                            <li key={i}>
                              <p>
                                {line.quantity} x {line.medicine}
                              </p>
                              <span className="slip-value">{money(line.amount)}</span>
                            </li>
                          ))}
                        </ul>
                        {stage === "ready" && !isAdmin && (
                          <p className="cheaper">Collect these at the hospital pharmacy.</p>
                        )}
                        <div className="slip-foot">
                          <p className="bill-amount">{money(s.total)}</p>
                          {stage === "unbilled" && isAdmin && (
                            <button
                              className="button primary"
                              disabled={billing.busy}
                              onClick={() =>
                                billing.run(async () => {
                                  await api.billSale(s.id);
                                  done("Bill created");
                                })
                              }
                            >
                              Create bill
                            </button>
                          )}
                          {stage === "unpaid" && (
                            <Link className="button primary" to="/payments">
                              {isAdmin ? "Take payment" : "Pay"}
                            </Link>
                          )}
                          {stage === "ready" && isAdmin && (
                            <button
                              className="button primary"
                              onClick={() => setOpen({ kind: "handOver", sale: s, bill })}
                            >
                              Hand over
                            </button>
                          )}
                          {stage !== "cancelled" && (
                            <button className="button" onClick={() => setOpen({ kind: "items", sale: s, bill })}>
                              Bill
                            </button>
                          )}
                          {isAdmin && (stage === "unbilled" || stage === "unpaid") && (
                            <button className="text-button" onClick={() => setOpen({ kind: "cancel", sale: s })}>
                              Cancel order
                            </button>
                          )}
                        </div>
                      </>
                    )}
                  </PopCard>
                );
              })}
            </ul>
          );
        }}
      </Loaded>

      {open?.kind === "new" && (
        <CounterSaleDialog
          onSaved={(sale) =>
            done(
              sale.billed
                ? "Medicines set aside and billed"
                : "Medicines set aside, but the bill failed. Choose Create bill to try again.",
            )
          }
          onClose={close}
        />
      )}
      {open?.kind === "items" && <ItemsDialog sale={open.sale} bill={open.bill} onClose={close} />}
      {open?.kind === "handOver" && <HandOverDialog sale={open.sale} onDone={done} onClose={close} />}
      {open?.kind === "cancel" && (
        <ConfirmDialog
          title="Cancel this order?"
          confirmLabel="Cancel order"
          cancelLabel="Keep order"
          onClose={close}
          onConfirm={async () => {
            await api.cancelSale(open.sale.id);
            done("Order cancelled and medicines put back");
          }}
        >
          The medicines for {open.sale.patientName} go back into stock, and the unpaid bill is cancelled.
        </ConfirmDialog>
      )}
    </>
  );
}

/** Shows what to take off the shelf, down to the batch. */
function HandOverDialog({
  sale,
  onDone,
  onClose,
}: {
  sale: Sale;
  onDone: (message: string) => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  return (
    <Dialog title={`Hand over to ${sale.patientName}`} onClose={onClose}>
      <p>Check each medicine against this list. The order is paid.</p>
      <ul className="slip-items">
        {sale.lines.flatMap((line, i) =>
          line.portions.map((p) => (
            <li key={`${i}-${p.batchNumber}`}>
              <p>
                <strong>{line.medicine}</strong>
              </p>
              <p>
                Batch {p.batchNumber}, expires {expiryLabel(p.expiry)}
              </p>
              <span className="slip-value">{p.quantity}</span>
            </li>
          )),
        )}
      </ul>
      <ErrorNote>{error}</ErrorNote>
      <div className="actions">
        <button
          className="button primary"
          disabled={busy}
          onClick={() =>
            run(async () => {
              await api.handOverSale(sale.id);
              onDone("Medicines handed over");
            })
          }
        >
          Hand over
        </button>
      </div>
    </Dialog>
  );
}
