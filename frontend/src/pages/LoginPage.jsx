import React, { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const PORTAL_CONFIG = {
  ORGANIZATION: {
    requiredRole: 'ORGANIZATION',
    badge: 'Organization Portal',
    badgeClass: 'bg-success-subtle text-success border border-success-subtle',
    title: 'Organization Sign In',
    subtitle: 'Sign in with your organization account to supply materials or request stock.',
    placeholder: 'you@organization.local',
    submitLabel: 'Sign In as Organization',
    submitBtnClass: 'btn-success',
    defaultRedirect: '/dashboard',
    icon: 'bi-buildings',
    otherPortalLabel: 'Are you a Network Reviewer?',
    otherPortalLinkText: 'Go to Reviewer Login',
    otherPortalPath: '/reviewer/login',
    showRegister: true,
  },
  VERIFIER: {
    requiredRole: 'VERIFIER',
    badge: 'Reviewer Portal',
    badgeClass: 'bg-dark text-white',
    title: 'Reviewer Login',
    subtitle: 'Dedicated sign-in for Network Verifiers reviewing flagged listings, disputes, and organizations.',
    placeholder: 'reviewer@reloop.local',
    submitLabel: 'Sign In as Reviewer',
    submitBtnClass: 'btn-dark',
    defaultRedirect: '/dashboard',
    icon: 'bi-shield-check',
    otherPortalLabel: 'Representing an organization?',
    otherPortalLinkText: 'Go to Organization Sign In',
    otherPortalPath: '/login',
    showRegister: false,
  },
};

function LoginPage({ portal = 'ORGANIZATION' }) {
  const cfg = PORTAL_CONFIG[portal] || PORTAL_CONFIG.ORGANIZATION;
  const isVerifierPortal = cfg.requiredRole === 'VERIFIER';

  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const requestedFrom = location.state?.from?.pathname;
  const isCrossPortalTarget =
    (isVerifierPortal && ['/requests', '/exchanges', '/listings/new'].some((p) => requestedFrom?.startsWith(p))) ||
    (!isVerifierPortal && requestedFrom?.startsWith('/verifier'));
  const redirectTo = requestedFrom && !isCrossPortalTarget ? requestedFrom : cfg.defaultRedirect;

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [wrongPortal, setWrongPortal] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    setError('');
    setWrongPortal(false);
    setSubmitting(false);
  }, [portal]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setWrongPortal(false);
    if (!email.trim() || !password) {
      setError('Email and password are required.');
      return;
    }
    setSubmitting(true);
    try {
      await login(email.trim(), password, { requiredRole: cfg.requiredRole });
      navigate(redirectTo, { replace: true });
    } catch (err) {
      if (err.code === 'WRONG_PORTAL_ROLE') {
        setWrongPortal(true);
        setError(err.message);
      } else if (!err.response) {
        setError('Unable to reach the backend server. Please wait a moment or check that the API server is running.');
      } else {
        const data = err.response.data;
        const firstFieldError = data?.fieldErrors ? Object.values(data.fieldErrors)[0] : '';
        if (firstFieldError) {
          setError(firstFieldError);
        } else if (err.response.status >= 500 && !data?.message) {
          setError('Server connection error. Make sure the Spring Boot backend and MySQL are running.');
        } else {
          setError(data?.message || 'Invalid email or password.');
        }
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="row justify-content-center">
        <div className="col-md-6 col-lg-5">
          <div className={`card reloop-auth-card border-0 ${isVerifierPortal ? 'border-top border-4 border-dark' : 'border-top border-4 border-success'}`}>
            <div className="card-body p-4">
              <div className="d-flex justify-content-between align-items-center mb-2">
                <span className={`badge ${cfg.badgeClass}`}>
                  <i className={`bi ${cfg.icon} me-1`}></i>
                  {cfg.badge}
                </span>
              </div>
              <h3 className="fw-bold mb-1">{cfg.title}</h3>
              <p className="text-muted small mb-4">{cfg.subtitle}</p>

              {error && (
                <div className="alert alert-danger py-2 small" role="alert">
                  <i className="bi bi-exclamation-circle-fill me-2"></i>
                  {error}
                  {wrongPortal && (
                    <div className="mt-2">
                      <Link to={cfg.otherPortalPath} className="alert-link">
                        {cfg.otherPortalLinkText} →
                      </Link>
                    </div>
                  )}
                </div>
              )}

              <form onSubmit={handleSubmit} noValidate>
                <div className="mb-3">
                  <label htmlFor="loginEmail" className="form-label fw-semibold">
                    {isVerifierPortal ? 'Reviewer Email Address' : 'Organization Email Address'}
                  </label>
                  <input
                    id="loginEmail"
                    type="email"
                    className="form-control"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder={cfg.placeholder}
                    required
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="loginPassword" className="form-label fw-semibold">
                    Password
                  </label>
                  <div className="input-group">
                    <input
                      id="loginPassword"
                      type={showPassword ? 'text' : 'password'}
                      className="form-control"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      required
                    />
                    <button
                      type="button"
                      className="btn btn-outline-secondary"
                      onClick={() => setShowPassword((prev) => !prev)}
                      aria-label={showPassword ? 'Hide password' : 'Show password'}
                      title={showPassword ? 'Hide password' : 'Show password'}
                    >
                      <i className={`bi ${showPassword ? 'bi-eye-slash' : 'bi-eye'}`}></i>
                    </button>
                  </div>
                </div>

                <button
                  type="submit"
                  className={`btn ${cfg.submitBtnClass} w-100 fw-semibold`}
                  disabled={submitting}
                >
                  {submitting ? 'Signing in...' : cfg.submitLabel}
                </button>
              </form>

              {cfg.showRegister && (
                <div className="text-center small mt-3">
                  New organization? <Link to="/register">Register your organization account</Link>
                </div>
              )}

              <hr className="my-3" />
              <div className="text-center small text-muted">
                {cfg.otherPortalLabel}{' '}
                <Link to={cfg.otherPortalPath} className="fw-semibold text-decoration-none">
                  {cfg.otherPortalLinkText}
                </Link>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default LoginPage;
