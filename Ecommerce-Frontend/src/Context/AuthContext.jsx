import { createContext, useCallback, useEffect, useState } from "react";
import API from "../axios";
import {
  clearAccessToken,
  registerAuthFailureHandler,
  setAccessToken,
} from "../utils/authTokenStore";

const AuthContext = createContext({
  user: null,
  isLoading: true,
  isAuthenticated: false,
  isAdmin: false,
  login: async () => {},
  register: async () => {},
  logout: async () => {},
});

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    registerAuthFailureHandler(() => {
      setUser(null);
    });
    return () => registerAuthFailureHandler(null);
  }, []);

  useEffect(() => {
    let ignore = false;
    const restoreSession = async () => {
      try {
        const response = await API.post("/auth/refresh");
        if (!ignore && response.data?.accessToken) {
          setAccessToken(response.data.accessToken);
          setUser(response.data.user);
        }
      } catch {
        if (!ignore) {
          clearAccessToken();
          setUser(null);
        }
      } finally {
        if (!ignore) {
          setIsLoading(false);
        }
      }
    };

    restoreSession();
    return () => {
      ignore = true;
    };
  }, []);

  const login = useCallback(async (email, password) => {
    const response = await API.post("/auth/login", { email, password });
    setAccessToken(response.data.accessToken);
    setUser(response.data.user);
    return response.data.user;
  }, []);

  const register = useCallback(async (fullName, email, password) => {
    const response = await API.post("/auth/register", { fullName, email, password });
    setAccessToken(response.data.accessToken);
    setUser(response.data.user);
    return response.data.user;
  }, []);

  const logout = useCallback(async () => {
    try {
      await API.post("/auth/logout");
    } catch {
      // Ignore network errors on logout; still clear local memory state.
    } finally {
      clearAccessToken();
      setUser(null);
    }
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        isLoading,
        isAuthenticated: Boolean(user),
        isAdmin: user?.role === "ADMIN",
        login,
        register,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export default AuthContext;
