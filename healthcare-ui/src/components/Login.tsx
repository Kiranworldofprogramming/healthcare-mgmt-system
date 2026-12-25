"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { signIn } from "@/services/service";
import { showError } from "./alerts";
import { useSpinner } from "./SpinnerProvider";

export default function Login() {
  const router = useRouter();
  const withSpinner = useSpinner();
  const [userName, setUserName] = useState("");
  const [password, setPassword] = useState("");

  const handleSubmit = async (e: React.SubmitEvent) => {
    e.preventDefault();
    try {
      await withSpinner(signIn(userName, password));
      router.replace("/");
      router.refresh();
    } catch (error) {
      showError(error, "Login failed");
    }
  };

  return (
    <div className="modal show d-block" style={{ backgroundColor: "rgba(18, 19, 19, 0.85)" }}>
      <div className="modal-dialog modal-dialog-centered">
        <div className="modal-content">
          <div className="modal-body">
            <h4 className="mb-3 text-center">LOGIN</h4>
            <div className="row justify-content-center">
              <form onSubmit={handleSubmit}>
                <div className="mb-3">
                  <label htmlFor="userName" className="form-label">
                    User Name
                  </label>
                  <input
                    className="form-control"
                    id="userName"
                    autoComplete="username"
                    value={userName}
                    onChange={(e) => setUserName(e.target.value)}
                    placeholder="Enter your username"
                    required
                  />
                </div>
                <div className="mb-3">
                  <label htmlFor="password" className="form-label">
                    Password
                  </label>
                  <input
                    type="password"
                    className="form-control"
                    id="password"
                    autoComplete="current-password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Enter your password"
                    required
                  />
                </div>
                <button type="submit" className="btn btn-dark w-100">
                  Login
                </button>
                <p className="mt-3 mb-0 text-center">
                  New patient? <Link href="/register">Create an account</Link>
                </p>
              </form>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
