"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { PASSWORD_HINT } from "@/lib/validation";
import { signIn, signUp } from "@/services/service";
import { showError } from "./alerts";
import { useSpinner } from "./SpinnerProvider";

const initialForm = {
  firstName: "",
  lastName: "",
  email: "",
  phone: "",
  age: "",
  username: "",
  password: "",
};

const fields = [
  { id: "firstName", label: "First Name", type: "text", maxLength: 15, autoComplete: "given-name" },
  { id: "lastName", label: "Last Name", type: "text", maxLength: 15, autoComplete: "family-name" },
  { id: "email", label: "Email", type: "email", maxLength: 50, autoComplete: "email" },
  { id: "phone", label: "Phone", type: "tel", maxLength: 30, autoComplete: "tel" },
  { id: "age", label: "Age", type: "number", min: 0, max: 100, autoComplete: "off" },
  { id: "username", label: "User Name", type: "text", maxLength: 20, autoComplete: "username" },
  {
    id: "password",
    label: "Password",
    type: "password",
    maxLength: 40,
    autoComplete: "new-password",
    hint: PASSWORD_HINT,
  },
] as const;

export default function Register() {
  const router = useRouter();
  const withSpinner = useSpinner();
  const [form, setForm] = useState(initialForm);

  const register = async () => {
    await signUp({ ...form, age: Number(form.age) });
    await signIn(form.username.trim(), form.password);
  };

  const handleSubmit = async (e: React.SubmitEvent) => {
    e.preventDefault();
    try {
      await withSpinner(register());
      router.replace("/");
      router.refresh();
    } catch (error) {
      showError(error, "Not registered");
    }
  };

  return (
    <div className="modal show d-block" style={{ backgroundColor: "rgba(18, 19, 19, 0.85)" }}>
      <div className="modal-dialog modal-dialog-centered">
        <div className="modal-content">
          <div className="modal-body">
            <h4 className="mb-3 text-center">PATIENT REGISTRATION</h4>
            <form onSubmit={handleSubmit} className="row">
              {fields.map(({ id, label, ...field }) => (
                <div key={id} className={`mb-3 ${id === "password" ? "col-12" : "col-6"}`}>
                  <label htmlFor={id} className="form-label">
                    {label}
                  </label>
                  <input
                    required
                    id={id}
                    className="form-control"
                    type={field.type}
                    autoComplete={field.autoComplete}
                    maxLength={"maxLength" in field ? field.maxLength : undefined}
                    min={"min" in field ? field.min : undefined}
                    max={"max" in field ? field.max : undefined}
                    aria-describedby={"hint" in field ? `${id}-hint` : undefined}
                    value={form[id]}
                    onChange={(e) => setForm((previous) => ({ ...previous, [id]: e.target.value }))}
                  />
                  {"hint" in field && (
                    <div className="form-text" id={`${id}-hint`}>
                      {field.hint}
                    </div>
                  )}
                </div>
              ))}
              <div className="col-12">
                <button type="submit" className="btn btn-dark w-100">
                  Register
                </button>
                <p className="mt-3 mb-0 text-center">
                  Already registered? <Link href="/login">Login</Link>
                </p>
              </div>
            </form>
          </div>
        </div>
      </div>
    </div>
  );
}
