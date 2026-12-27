import { Navigate, Route, Routes } from "react-router";
import { useAuth } from "./auth";
import Layout from "./Layout";
import Appointments from "./pages/Appointments";
import Assistant from "./pages/Assistant";
import Book from "./pages/Book";
import Data from "./pages/Data";
import Doctors from "./pages/Doctors";
import Guide from "./pages/Guide";
import Landing from "./pages/Landing";
import Payments from "./pages/Payments";
import { Patients } from "./pages/People";
import Pharmacy from "./pages/Pharmacy";
import Profile from "./pages/Profile";
import { Login, Register } from "./pages/Welcome";
import { ErrorNote } from "./ui";

export default function App() {
  const { user, ready, error, retry } = useAuth();

  if (!ready) {
    return (
      <main className="starting">
        {error ? (
          <>
            <ErrorNote>{error}</ErrorNote>
            <button className="button" onClick={retry}>
              Try again
            </button>
          </>
        ) : (
          <p className="loading">Loading…</p>
        )}
      </main>
    );
  }

  if (!user) {
    return (
      <Routes>
        <Route index element={<Landing />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    );
  }

  // Each role only gets its own pages. The server enforces the same rules on the data.
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Appointments />} />
        <Route path="/assistant" element={<Assistant />} />
        <Route path="/guide" element={<Guide />} />
        <Route path="/pharmacy" element={<Pharmacy />} />
        {user.role === "ROLE_ADMIN" && (
          <>
            <Route path="/doctors" element={<Doctors />} />
            <Route path="/patients" element={<Patients />} />
            <Route path="/data" element={<Data />} />
            <Route path="/payments" element={<Payments />} />
          </>
        )}
        {user.role === "ROLE_PATIENT" && (
          <>
            <Route path="/book" element={<Book />} />
            <Route path="/payments" element={<Payments />} />
            <Route path="/profile" element={<Profile />} />
          </>
        )}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
