"use client";

import { useRouter } from "next/navigation";

export default function Unauthorized() {
  const router = useRouter();
  return (
    <div className="d-flex justify-content-center align-items-center" style={{ height: "100vh" }}>
      <div>
        Unauthorized{" "}
        <button className="mx-2 btn btn-danger" onClick={() => router.back()}>
          Go Back
        </button>
      </div>
    </div>
  );
}
