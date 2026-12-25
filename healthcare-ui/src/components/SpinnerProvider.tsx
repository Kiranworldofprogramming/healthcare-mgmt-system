"use client";

import { createContext, useCallback, useContext, useState } from "react";

type WithSpinner = <T>(work: Promise<T>) => Promise<T>;

const SpinnerContext = createContext<WithSpinner>((work) => work);

/** Returns a function that shows the loading overlay until the given promise settles. */
export const useSpinner = () => useContext(SpinnerContext);

export default function SpinnerProvider({ children }: { children: React.ReactNode }) {
  const [pending, setPending] = useState(0);

  const withSpinner = useCallback<WithSpinner>(async (work) => {
    setPending((count) => count + 1);
    try {
      return await work;
    } finally {
      setPending((count) => count - 1);
    }
  }, []);

  return (
    <SpinnerContext.Provider value={withSpinner}>
      {pending > 0 && (
        <div
          className="modal show d-block"
          style={{ backgroundColor: "rgba(0,0,0,0.5)", zIndex: 1060 }}
        >
          <div className="modal-dialog modal-dialog-centered d-flex justify-content-center">
            <div className="spinner-border text-danger" role="status">
              <span className="visually-hidden">Loading</span>
            </div>
          </div>
        </div>
      )}
      {children}
    </SpinnerContext.Provider>
  );
}
