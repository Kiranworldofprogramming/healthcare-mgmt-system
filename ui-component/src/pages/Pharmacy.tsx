import { useState } from "react";
import { useUser } from "../auth";
import Medicines from "../pharmacy/Medicines";
import Orders from "../pharmacy/Orders";
import Prescriptions from "../pharmacy/Prescriptions";
import type { User } from "../types";

type View = "prescriptions" | "orders" | "medicines";
const labels: Record<View, string> = {
  prescriptions: "Prescriptions",
  orders: "Orders",
  medicines: "Medicines",
};
const views: Record<User["role"], View[]> = {
  ROLE_ADMIN: ["prescriptions", "orders", "medicines"],
  ROLE_DOCTOR: ["prescriptions", "medicines"],
  ROLE_PATIENT: ["prescriptions", "orders", "medicines"],
};

export default function Pharmacy() {
  const { role } = useUser();
  const [view, setView] = useState<View>("prescriptions");
  return (
    <div className="directory">
      <div className="page-head">
        <h1>Pharmacy</h1>
      </div>
      <div className="filters" role="group" aria-label="Show">
        {views[role].map((v) => (
          <button key={v} aria-pressed={v === view} onClick={() => setView(v)}>
            {labels[v]}
          </button>
        ))}
      </div>
      {view === "prescriptions" && <Prescriptions onPrepared={() => setView("orders")} />}
      {view === "orders" && <Orders />}
      {view === "medicines" && <Medicines />}
    </div>
  );
}
