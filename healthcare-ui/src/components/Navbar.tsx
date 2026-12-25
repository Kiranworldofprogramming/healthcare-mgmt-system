"use client";

import Link from "next/link";
import type { SessionUser } from "@/lib/types";
import { signOut } from "@/services/service";
import { showError } from "./alerts";
import { useSpinner } from "./SpinnerProvider";

export default function Navbar({ user }: { user: SessionUser }) {
  const withSpinner = useSpinner();

  const logout = async () => {
    try {
      await withSpinner(signOut());
      // A full page load also clears anything Next.js cached for this user.
      // eslint-disable-next-line @next/next/no-location-assign-relative-destination
      window.location.assign("/login");
    } catch (error) {
      showError(error);
    }
  };

  return (
    <div className="navbar-wrapper d-flex justify-content-between align-items-center bg-dark px-3">
      <div>
        <h3 className="text-white">Smart Healthcare System</h3>
      </div>
      <div>
        <Link href="/" className="text-decoration-none text-white mx-2">
          Home
        </Link>
        {user.role === "ROLE_ADMIN" && (
          <Link href="/newdoctor" className="text-decoration-none text-white mx-2">
            New Doctor
          </Link>
        )}
        {user.role === "ROLE_PATIENT" && (
          <Link href="/newappointment" className="text-decoration-none text-white mx-2">
            New Appointment
          </Link>
        )}
        <span className="text-white">Hi, {user.profile?.firstName ?? "Admin"}</span>
        <button className="bg-white text-black p-2 btn mx-4" onClick={logout}>
          Logout
        </button>
      </div>
    </div>
  );
}
