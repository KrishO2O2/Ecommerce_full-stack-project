import axios from "axios";
import {
  clearAccessToken,
  getAccessToken,
  notifyAuthFailure,
  setAccessToken,
} from "./utils/authTokenStore";

const baseURL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api/v1";

const API = axios.create({
  baseURL,
  withCredentials: true,
});

const AUTH_BYPASS_PATHS = [
  "/auth/login",
  "/auth/register",
  "/auth/refresh",
  "/auth/logout",
];

let refreshPromise = null;

API.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) {
    config.headers = config.headers || {};
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

API.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error?.config;
    const status = error?.response?.status;
    const requestUrl = originalRequest?.url || "";

    const isAuthBypass = AUTH_BYPASS_PATHS.some((path) => requestUrl.includes(path));

    if (status === 401 && originalRequest && !originalRequest._retry && !isAuthBypass) {
      originalRequest._retry = true;
      try {
        if (!refreshPromise) {
          refreshPromise = axios
            .post(`${baseURL}/auth/refresh`, null, { withCredentials: true })
            .finally(() => {
              refreshPromise = null;
            });
        }
        const refreshResponse = await refreshPromise;
        const newToken = refreshResponse.data?.accessToken;
        if (newToken) {
          setAccessToken(newToken);
          originalRequest.headers = originalRequest.headers || {};
          originalRequest.headers.Authorization = `Bearer ${newToken}`;
          return API(originalRequest);
        }
      } catch {
        clearAccessToken();
        notifyAuthFailure();
      }
    }

    return Promise.reject(error);
  }
);

export default API;
