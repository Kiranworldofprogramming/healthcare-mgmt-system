import { api } from "../api";
import { useAuth } from "../auth";
import { PatientForm } from "../forms";
import { useToast } from "../ui";

export default function Profile() {
  const { user, setUser } = useAuth();
  const toast = useToast();
  if (user?.role !== "ROLE_PATIENT") return null;
  return (
    <>
      <div className="page-head">
        <h1>Your details</h1>
      </div>
      <div className="narrow">
        <PatientForm
          patient={user.profile}
          submitLabel="Save changes"
          onSave={async (input) => {
            setUser({ ...user, profile: await api.updatePatient(user.profile.id, input) });
            toast("Changes saved");
          }}
        />
      </div>
    </>
  );
}
