import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { formatProblemMessage } from "../utils/problemDetail";

const Register = () => {
  const { register } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from?.pathname || "/";

  const [fullName, setFullName] = useState("");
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
      await register(fullName, email, password);
      navigate(redirectTo, { replace: true });
    } catch (error) {
      setErrorMessage(formatProblemMessage(error, "Unable to register account. Please try again."));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="surface-card p-4 p-md-5 mx-auto" style={{ maxWidth: "460px" }}>
        <div className="text-center mb-4">
          <h1 className="h3 fw-bold mb-1">Create your account</h1>
          <p className="text-body-secondary small mb-0">
            Join ByteBazaar to track orders and manage your cart
          </p>
        </div>

        {errorMessage && (
          <div className="alert alert-danger small" role="alert" aria-live="polite">
            {errorMessage}
          </div>
        )}

        <form onSubmit={handleSubmit} className="d-flex flex-column gap-3">
          <div>
            <label htmlFor="registerName" className="form-label fw-medium">
              Full name <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              id="registerName"
              name="fullName"
              type="text"
              className="form-control"
              placeholder="Aarav Sharma"
              autoComplete="name"
              minLength={2}
              maxLength={120}
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              required
            />
          </div>

          <div>
            <label htmlFor="registerEmail" className="form-label fw-medium">
              Email <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              id="registerEmail"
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
            <label htmlFor="registerPassword" className="form-label fw-medium">
              Password <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <div className="input-group">
              <input
                id="registerPassword"
                name="password"
                type={showPassword ? "text" : "password"}
                className="form-control"
                placeholder="At least 8 characters"
                autoComplete="new-password"
                minLength={8}
                maxLength={100}
                aria-describedby="passwordHelp"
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
            <div id="passwordHelp" className="form-text">
              Minimum 8 characters.
            </div>
          </div>

          <button
            type="submit"
            className="btn btn-primary w-100 py-2 fw-semibold mt-1"
            disabled={submitting}
          >
            {submitting ? "Creating account..." : "Create account"}
          </button>
        </form>

        <p className="text-center small text-body-secondary mt-4 mb-0">
          Already have an account?{" "}
          <Link to="/login" state={{ from: location.state?.from }} className="fw-semibold">
            Sign in
          </Link>
        </p>
      </div>
    </div>
  );
};

export default Register;
