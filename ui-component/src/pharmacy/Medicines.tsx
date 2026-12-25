import { useState } from "react";
import { Droplet, Milk, Package, Pill, Syringe, Wind, type LucideIcon } from "lucide-react";
import { api, type MedicineInput } from "../api";
import { useUser } from "../auth";
import { formValues } from "../forms";
import { money } from "../format";
import { useAction, useLoad } from "../hooks";
import { PopCard } from "../PopCard";
import type { Batch, Medicine, MedicineForm } from "../types";
import { Dialog, ErrorNote, Field, Loaded, useToast } from "../ui";
import {
  cheaperOption,
  expiryLabel,
  forms,
  isEquivalent,
  monthFromNow,
  nameOf,
  packPrice,
  unitsOf,
} from "./pricing";

const EXPIRY_WARNING_MONTHS = 3;

const isExpired = (batch: Batch) => batch.expiry < monthFromNow(0);
const expiresSoon = (batch: Batch) =>
  !isExpired(batch) && batch.expiry <= monthFromNow(EXPIRY_WARNING_MONTHS);

const stockFilters: Record<string, { label: string; match: (m: Medicine) => boolean }> = {
  all: { label: "All medicines", match: (m) => m.active },
  low: { label: "Low or out of stock", match: (m) => m.active && m.available <= m.reorderLevel },
  expiring: {
    label: `Expired or expiring in ${EXPIRY_WARNING_MONTHS} months`,
    match: (m) => (m.batches ?? []).some((b) => isExpired(b) || expiresSoon(b)),
  },
  stopped: { label: "No longer sold", match: (m) => !m.active },
};

function MedicineDialog({
  medicine,
  onSaved,
  onClose,
}: {
  medicine?: Medicine;
  onSaved: (message: string) => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  return (
    <Dialog title={medicine ? `Edit ${nameOf(medicine)}` : "Add medicine"} onClose={onClose}>
      <form
        onSubmit={(e) => {
          const value = formValues(e);
          void run(async () => {
            const input: MedicineInput = {
              name: value("name"),
              genericName: value("genericName"),
              strength: value("strength"),
              form: value("form") as MedicineForm,
              packSize: Number(value("packSize")),
              manufacturer: value("manufacturer"),
              prescriptionOnly: value("prescriptionOnly") === "on",
              reorderLevel: Number(value("reorderLevel")),
              active: medicine ? value("active") === "on" : true,
            };
            if (medicine) await api.updateMedicine(medicine.id, input);
            else await api.addMedicine(input);
            onSaved(medicine ? "Changes saved" : "Medicine added. Now add its stock.");
          });
        }}
      >
        <div className="pair">
          <Field
            label="Brand name"
            name="name"
            maxLength={80}
            defaultValue={medicine?.name}
            autoComplete="off"
          />
          <Field
            label="Strength"
            name="strength"
            maxLength={50}
            defaultValue={medicine?.strength}
            autoComplete="off"
            hint="For example, 500 mg"
          />
        </div>
        <Field
          label="Salt or generic name"
          name="genericName"
          maxLength={150}
          defaultValue={medicine?.genericName}
          autoComplete="off"
          hint="Spell it the same for every brand. Cheaper options are found by this name."
        />
        <div className="pair">
          <div className="field">
            <label htmlFor="medicine-form">Form</label>
            <select id="medicine-form" name="form" defaultValue={medicine?.form ?? "TABLET"}>
              {Object.entries(forms).map(([form, { label }]) => (
                <option key={form} value={form}>
                  {label}
                </option>
              ))}
            </select>
          </div>
          <Field
            label="Units in a pack"
            name="packSize"
            type="number"
            min={1}
            max={1000}
            defaultValue={medicine?.packSize}
            hint="10 for a strip of 10 tablets, 1 for a bottle"
          />
        </div>
        <div className="pair">
          <Field
            label="Manufacturer"
            name="manufacturer"
            maxLength={80}
            defaultValue={medicine?.manufacturer}
            autoComplete="off"
          />
          <Field
            label="Warn when this many units are left"
            name="reorderLevel"
            type="number"
            min={0}
            max={100000}
            defaultValue={medicine?.reorderLevel}
          />
        </div>
        <label className="check">
          <input
            type="checkbox"
            name="prescriptionOnly"
            defaultChecked={medicine?.prescriptionOnly ?? true}
          />
          Only sold on a prescription (Schedule H, H1 or X)
        </label>
        {medicine && (
          <label className="check">
            <input type="checkbox" name="active" defaultChecked={medicine.active} />
            Sold here
          </label>
        )}
        <ErrorNote>{error}</ErrorNote>
        <div className="actions">
          <button className="button primary" disabled={busy}>
            {medicine ? "Save changes" : "Add medicine"}
          </button>
        </div>
      </form>
    </Dialog>
  );
}

function AddStockDialog({
  medicine,
  onSaved,
  onClose,
}: {
  medicine: Medicine;
  onSaved: (message: string) => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  const [packs, setPacks] = useState("");
  return (
    <Dialog title={`Add stock of ${nameOf(medicine)}`} onClose={onClose}>
      <form
        onSubmit={(e) => {
          const value = formValues(e);
          void run(async () => {
            await api.addStock(medicine.id, {
              number: value("number"),
              expiry: value("expiry"),
              mrp: Math.round(Number(value("mrp")) * 100),
              quantity: Number(packs) * medicine.packSize,
            });
            onSaved("Stock added");
          });
        }}
      >
        <div className="pair">
          <Field label="Batch number" name="number" maxLength={30} autoComplete="off" />
          <Field
            label="Expiry month"
            name="expiry"
            type="month"
            min={monthFromNow(0)}
            max="2099-12"
            pattern="20[0-9]{2}-(0[1-9]|1[0-2])"
            placeholder="2027-06"
          />
        </div>
        <div className="pair">
          <Field
            label="MRP of a pack in rupees"
            name="mrp"
            type="number"
            inputMode="decimal"
            min={0.01}
            max={500000}
            step={0.01}
            hint="As printed, including tax"
          />
          <Field
            label="Packs"
            type="number"
            min={1}
            max={Math.floor(100000 / medicine.packSize)}
            value={packs}
            onChange={(e) => setPacks(e.target.value)}
            hint={
              Number(packs) > 0
                ? unitsOf(medicine, Number(packs) * medicine.packSize)
                : `${unitsOf(medicine, medicine.packSize)} in each`
            }
          />
        </div>
        <ErrorNote>{error}</ErrorNote>
        <div className="actions">
          <button className="button primary" disabled={busy}>
            Add stock
          </button>
        </div>
      </form>
    </Dialog>
  );
}

function BatchesDialog({
  medicine,
  onSaved,
  onClose,
}: {
  medicine: Medicine;
  onSaved: (message: string) => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();
  const [removing, setRemoving] = useState<Batch | null>(null);
  const batches = (medicine.batches ?? []).toSorted((a, b) => a.expiry.localeCompare(b.expiry));
  return (
    <Dialog title={`Batches of ${nameOf(medicine)}`} onClose={onClose}>
      {batches.length === 0 && <p className="empty">No stock.</p>}
      <ul className="slip-items">
        {batches.map((b) => (
          <li key={b.id}>
            <p>
              <strong>Batch {b.number}</strong>, expires {expiryLabel(b.expiry)}
              {isExpired(b) && " (expired, not sold)"}
              {expiresSoon(b) && " (soon)"}
            </p>
            <p>
              {money(b.mrp)} a pack.{" "}
              <button className="text-button" onClick={() => setRemoving(b)}>
                Remove stock
              </button>
            </p>
            <span className="slip-value">{unitsOf(medicine, b.quantity)}</span>
          </li>
        ))}
      </ul>
      {removing && (
        <form
          key={removing.id}
          onSubmit={(e) => {
            const value = formValues(e);
            void run(async () => {
              await api.removeStock(medicine.id, removing.id, Number(value("quantity")));
              onSaved("Stock removed");
            });
          }}
        >
          <Field
            label={`How many to remove from batch ${removing.number}`}
            name="quantity"
            type="number"
            min={1}
            max={removing.quantity}
            defaultValue={removing.quantity}
            hint="For units that are damaged, lost or expired. Sales reduce the stock by themselves."
          />
          <ErrorNote>{error}</ErrorNote>
          <div className="actions">
            <button className="button danger" disabled={busy}>
              Remove stock
            </button>
            <button type="button" className="button" onClick={() => setRemoving(null)}>
              Keep it
            </button>
          </div>
        </form>
      )}
    </Dialog>
  );
}

const formIcons: Record<MedicineForm, LucideIcon> = {
  TABLET: Pill,
  CAPSULE: Pill,
  SYRUP: Milk,
  INJECTION: Syringe,
  CREAM: Package,
  DROPS: Droplet,
  INHALER: Wind,
  OTHER: Package,
};

function StockStatus({ medicine }: { medicine: Medicine }) {
  const level =
    medicine.available === 0 ? "none" : medicine.available <= medicine.reorderLevel ? "low" : "ok";
  return (
    <span className="status" data-stock={level}>
      {level === "none" ? "Out of stock" : `${unitsOf(medicine, medicine.available)} left`}
    </span>
  );
}

/** Every other brand with the same salt, strength and form, cheapest first. */
function OtherBrands({ medicine, all }: { medicine: Medicine; all: Medicine[] }) {
  const perUnit = (m: Medicine) => (m.mrp ?? Infinity) / m.packSize;
  const others = all
    .filter((m) => m.id !== medicine.id && m.active && isEquivalent(m, medicine))
    .sort((a, b) => perUnit(a) - perUnit(b));
  return (
    <section className="pop-more">
      <h3>Other brands of the same medicine</h3>
      {others.length === 0 ? (
        <p className="card-meta">None are sold here.</p>
      ) : (
        <ul>
          {others.map((m) => (
            <li key={m.id}>
              <strong>{nameOf(m)}</strong>
              <span>{m.available > 0 ? packPrice(m) : "Out of stock"}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

type Open = { kind: "add" } | { kind: "edit" | "stock" | "batches"; medicine: Medicine } | null;

/** The pharmacy's medicines with their prices and stock. Admins can also change them. */
export default function Medicines() {
  const isAdmin = useUser().role === "ROLE_ADMIN";
  const toast = useToast();
  const state = useLoad(api.medicines);
  const [search, setSearch] = useState("");
  const [filter, setFilter] = useState("all");
  const [open, setOpen] = useState<Open>(null);
  const close = () => setOpen(null);
  const saved = (message: string) => {
    close();
    toast(message);
    state.reload();
  };

  return (
    <>
      <div className="pharmacy-tools">
        <input
          className="search"
          type="search"
          placeholder="Search by brand or salt"
          aria-label="Search by brand or salt"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        {isAdmin && (
          <>
            <select aria-label="Show" value={filter} onChange={(e) => setFilter(e.target.value)}>
              {Object.entries(stockFilters).map(([id, { label }]) => (
                <option key={id} value={id}>
                  {label}
                </option>
              ))}
            </select>
            <button className="button primary" onClick={() => setOpen({ kind: "add" })}>
              Add medicine
            </button>
          </>
        )}
      </div>
      {!isAdmin && (
        <p className="hint">
          Prices are the MRP, including tax. Ask a doctor or pharmacist before switching to another brand.
        </p>
      )}
      <Loaded {...state}>
        {(all) => {
          const words = search.toLowerCase().split(/\s+/);
          const shown = all.filter((m) => {
            const text = `${nameOf(m)} ${m.genericName}`.toLowerCase();
            return stockFilters[filter].match(m) && words.every((word) => text.includes(word));
          });
          if (shown.length === 0) {
            return (
              <p className="empty">{all.length > 0 ? "No medicine matches." : "No medicines yet."}</p>
            );
          }
          return (
            <ul className="plates">
              {shown.map((m) => {
                const cheaper = cheaperOption(m, all);
                const Icon = formIcons[m.form];
                return (
                  <PopCard
                    key={m.id}
                    className="card"
                    name={nameOf(m)}
                    more={<OtherBrands medicine={m} all={all} />}
                  >
                    {(title) => (
                      <>
                        <div className="card-head">
                          <span className="avatar">
                            <Icon aria-hidden />
                          </span>
                          <div>
                            <h2>{title}</h2>
                            <p>{m.genericName}</p>
                          </div>
                        </div>
                        <div className="card-status">
                          <StockStatus medicine={m} />
                          {m.mrp !== null && (
                            <p className="stock-price">
                              <strong>{money(m.mrp)}</strong> for {unitsOf(m, m.packSize)}
                            </p>
                          )}
                        </div>
                        <p className="card-meta">
                          {forms[m.form].label} by {m.manufacturer}.{" "}
                          {m.prescriptionOnly ? "Needs a prescription." : "No prescription needed."}
                        </p>
                        {cheaper && (
                          <p className="cheaper">
                            Same medicine for less: <strong>{nameOf(cheaper)}</strong>, {packPrice(cheaper)}
                          </p>
                        )}
                        {isAdmin && (
                          <div className="row-actions">
                            {m.active && (
                              <button onClick={() => setOpen({ kind: "stock", medicine: m })}>
                                Add stock
                              </button>
                            )}
                            <button onClick={() => setOpen({ kind: "batches", medicine: m })}>Batches</button>
                            <button onClick={() => setOpen({ kind: "edit", medicine: m })}>Edit</button>
                          </div>
                        )}
                      </>
                    )}
                  </PopCard>
                );
              })}
            </ul>
          );
        }}
      </Loaded>

      {open?.kind === "add" && <MedicineDialog onSaved={saved} onClose={close} />}
      {open?.kind === "edit" && (
        <MedicineDialog medicine={open.medicine} onSaved={saved} onClose={close} />
      )}
      {open?.kind === "stock" && (
        <AddStockDialog medicine={open.medicine} onSaved={saved} onClose={close} />
      )}
      {open?.kind === "batches" && (
        <BatchesDialog medicine={open.medicine} onSaved={saved} onClose={close} />
      )}
    </>
  );
}
