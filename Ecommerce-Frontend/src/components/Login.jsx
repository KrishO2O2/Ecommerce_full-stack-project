import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { formatProblemMessage } from "../utils/problemDetail";

const Login = () => {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from?.pathname || "/";

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setErrorMessage("");
    try {
      await login(email, password);
      navigate(redirectTo, { replace: true });
    } catch (error) {
      setErrorMessage(formatProblemMessage(error, "Unable to sign in. Please check your credentials."));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="surface-card p-4 p-md-5 mx-auto" style={{ maxWidth: "460px" }}>
        <div className="text-center mb-4">
          <h1 className="h3 fw-bold mb-1">Sign in to ByteBazaar</h1>
          <p className="text-body-secondary small mb-0">
            Access your account and personalized shopping experience
          </p>
        </div>

        {errorMessage && (
          <div className="alert alert-danger small" role="alert" aria-live="polite">
            {errorMessage}
          </div>
        )}

        <form onSubmit={handleSubmit} className="d-flex flex-column gap-3">
          <div>
            <label htmlFor="loginEmail" className="form-label fw-medium">
              Email <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              id="loginEmail"
              name="email"
              type="email"
              className="form-control"
              placeholder="you@example.com"
              autoComplete="username"
              autoCapitalize="none"
              spellCheck={false}
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />
          </div>

          <div>
            <label htmlFor="loginPassword" className="form-label fw-medium">
              Password <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <div className="input-group">
              <input
                id="loginPassword"
                name="password"
                type={showPassword ? "text" : "password"}
                className="form-control"
                placeholder="Enter your password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
              />
              <button
                type="button"
                className="btn btn-outline-secondary"
                aria-pressed={showPassword}
                aria-label={showPassword ? "Hide password" : "Show password"}
                onClick={() => setShowPassword((prev) => !prev)}
              >
                <i className={showPassword ? "bi bi-eye-slash" : "bi bi-eye"} aria-hidden="true"></i>
              </button>
            </div>
          </div>

          <button
            type="submit"
            className="btn btn-primary w-100 py-2 fw-semibold mt-1"
            disabled={submitting}
          >
            {submitting ? "Signing in..." : "Sign in"}
          </button>
        </form>

        <p className="text-center small text-body-secondary mt-4 mb-0">
          Don't have an account?{" "}
          <Link to="/register" state={{ from: location.state?.from }} className="fw-semibold">
            Create one
          </Link>
        </p>
      </div>
    </div>
  );
};

export default Login;
