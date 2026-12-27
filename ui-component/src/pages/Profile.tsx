import { api } from "../api";
import { useAuth } from "../auth";
import { PatientForm } from "../forms";
import { fullName } from "../format";
import { Avatar, useToast } from "../ui";

export default function Profile() {
  const { user, setUser } = useAuth();
  const toast = useToast();
  if (user?.role !== "ROLE_PATIENT") return null;
  return (
    <div className="directory">
      <div className="page-head">
        <h1>Your details</h1>
      </div>
      <section className="narrow card form-card" aria-label="Your details">
        <div className="card-head">
          <Avatar person={user.profile} />
          <div>
            <h2>{fullName(user.profile)}</h2>
            <p>{user.profile.email}</p>
          </div>
        </div>
        <PatientForm
          patient={user.profile}
          submitLabel="Save changes"
          onSave={async (input) => {
            setUser({ ...user, profile: await api.updatePatient(user.profile.id, input) });
            toast("Changes saved");
          }}
        />
      </section>
    </div>
  );
}
