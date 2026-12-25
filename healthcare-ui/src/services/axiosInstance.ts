import axios from "axios";

// The session cookie is sent automatically, so no token handling is needed here.
const axiosInstance = axios.create({ baseURL: "/api" });

axiosInstance.interceptors.response.use(undefined, (error) => {
  // The session ended while the page was open. A failed sign-in stays on the form.
  if (error.response?.status === 401 && error.config?.url !== "/auth/signin") {
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination
    window.location.assign("/login");
  }
  return Promise.reject(error);
});

export default axiosInstance;
