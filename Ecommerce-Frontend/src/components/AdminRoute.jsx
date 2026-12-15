import { Link, Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";

const AdminRoute = ({ children }) => {
  const { isAuthenticated, isAdmin, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Checking permissions...</span>
        </div>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (!isAdmin) {
    return (
      <div className="container py-5">
        <div className="surface-card empty-state mx-auto" style={{ maxWidth: "520px" }}>
          <i className="bi bi-shield-lock" aria-hidden="true"></i>
          <h1 className="h4 fw-bold mb-2">Admin access required</h1>
          <p className="text-body-secondary mb-3">
            Your account does not have permission to manage catalog products.
          </p>
          <Link to="/" className="btn btn-primary btn-sm px-4">
            Back to storefront
          </Link>
        </div>
      </div>
    );
  }

  return children;
};

export default AdminRoute;
