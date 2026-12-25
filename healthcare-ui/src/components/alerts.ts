import Swal from "sweetalert2";
import { errorMessage } from "@/services/service";

export const showError = (error: unknown, title = "Error") =>
  Swal.fire({ title, text: errorMessage(error), icon: "error" });
