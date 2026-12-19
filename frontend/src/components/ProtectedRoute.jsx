import React from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { formatRole } from '../constants/materials';

function ProtectedRoute({ children, allowedRoles }) {
  const { isAuthenticated, user, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-success" role="status">
          <span className="visually-hidden">Loading session...</span>
        </div>
      </div>
    );
  }

  if (!isAuthenticated) {
    const loginPath = location.pathname.startsWith('/verifier') ? '/reviewer/login' : '/login';
    return <Navigate to={loginPath} replace state={{ from: location }} />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return (
      <div className="container py-5">
        <div className="alert alert-danger shadow-sm" role="alert">
          <h4 className="alert-heading">
            <i className="bi bi-shield-lock-fill me-2"></i>
            403 – Access Restricted
          </h4>
          <p className="mb-3">
            Your current role (<strong>{formatRole(user.role)}</strong>) does not have permission to view this page.
          </p>
          <Link to="/dashboard" className="btn btn-outline-danger btn-sm">
            Return to Dashboard
          </Link>
        </div>
      </div>
    );
  }

  return children;
}

export default ProtectedRoute;
