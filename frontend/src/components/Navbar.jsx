import React, { useEffect } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';

import { formatRole } from '../constants/materials';

function Navbar({ unreadCount, setUnreadCount }) {
  const { isAuthenticated, user, businessProfile, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  useEffect(() => {
    if (!isAuthenticated) {
      setUnreadCount(0);
      return;
    }
    let active = true;
    api.get('/notifications')
      .then(({ data }) => {
        if (active) setUnreadCount(data.unreadCount || 0);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [isAuthenticated, location.pathname, setUnreadCount]);

  const handleLogout = () => {
    const isVerifier = user?.role === 'VERIFIER';
    logout();
    navigate(isVerifier ? '/reviewer/login' : '/login');
  };

  return (
    <nav className="navbar navbar-expand-lg navbar-dark bg-success reloop-navbar sticky-top">
      <div className="container">
        <Link className="navbar-brand fw-bold d-flex align-items-center gap-2" to="/">
          <span className="reloop-brand-mark">
            <i className="bi bi-recycle"></i>
          </span>
          <span>ReLoop Market</span>
        </Link>
        <button
          className="navbar-toggler"
          type="button"
          data-bs-toggle="collapse"
          data-bs-target="#reloopNav"
          aria-controls="reloopNav"
          aria-expanded="false"
          aria-label="Toggle navigation"
        >
          <span className="navbar-toggler-icon"></span>
        </button>

        <div className="collapse navbar-collapse" id="reloopNav">
          <ul className="navbar-nav me-auto mb-2 mb-lg-0">
            {isAuthenticated && (
              <>
                <li className="nav-item">
                  <NavLink className="nav-link" to="/dashboard">Dashboard</NavLink>
                </li>
                {user?.role === 'VERIFIER' && (
                  <>
                    <li className="nav-item">
                      <NavLink className="nav-link" to="/verifier">Moderation Queue</NavLink>
                    </li>
                    <li className="nav-item">
                      <NavLink className="nav-link" to="/circularity">Reports</NavLink>
                    </li>
                  </>
                )}
                <li className="nav-item">
                  <NavLink className="nav-link" to="/marketplace">Marketplace</NavLink>
                </li>
                {user?.role === 'ORGANIZATION' && (
                  <>
                    <li className="nav-item">
                      <NavLink className="nav-link" to="/requests">Requests</NavLink>
                    </li>
                    <li className="nav-item">
                      <NavLink className="nav-link" to="/exchanges">Exchanges</NavLink>
                    </li>
                  </>
                )}
              </>
            )}
          </ul>

          <div className="d-flex align-items-center gap-2">
            {isAuthenticated ? (
              <div className="dropdown">
                <button
                  type="button"
                  className="btn btn-outline-light btn-sm dropdown-toggle d-flex align-items-center gap-2 position-relative"
                  data-bs-toggle="dropdown"
                  aria-expanded="false"
                >
                  <span className="badge bg-light text-success">
                    {formatRole(user.role)}
                  </span>
                  <span className="d-none d-sm-inline">
                    {businessProfile?.organizationName || user.name}
                  </span>
                  {unreadCount > 0 && (
                    <span className="badge rounded-pill bg-danger">
                      {unreadCount}
                    </span>
                  )}
                </button>
                <ul className="dropdown-menu dropdown-menu-end shadow-sm">
                  <li className="px-3 py-2 border-bottom">
                    <div className="fw-semibold small">{user.name}</div>
                    <div className="text-muted" style={{ fontSize: '0.75rem' }}>{user.email}</div>
                  </li>
                  <li>
                    <Link className="dropdown-item d-flex justify-content-between align-items-center" to="/notifications">
                      <span><i className="bi bi-bell me-2"></i>Notifications</span>
                      {unreadCount > 0 && (
                        <span className="badge rounded-pill bg-danger">{unreadCount}</span>
                      )}
                    </Link>
                  </li>
                  <li>
                    <Link className="dropdown-item" to="/circularity">
                      <i className="bi bi-bar-chart-line me-2"></i>Circularity Report
                    </Link>
                  </li>
                  <li>
                    <Link className="dropdown-item" to="/profile">
                      <i className="bi bi-building-gear me-2"></i>Profile
                    </Link>
                  </li>
                  <li><hr className="dropdown-divider" /></li>
                  <li>
                    <button
                      type="button"
                      className="dropdown-item text-danger"
                      onClick={handleLogout}
                    >
                      <i className="bi bi-box-arrow-right me-2"></i>Sign Out
                    </button>
                  </li>
                </ul>
              </div>
            ) : (
              <div className="d-flex flex-wrap align-items-center gap-2">
                <Link className="btn btn-outline-light btn-sm" to="/login">
                  Organization Sign In
                </Link>
                <Link className="btn btn-dark btn-sm border-light" to="/reviewer/login">
                  <i className="bi bi-shield-check me-1"></i>
                  Reviewer Login
                </Link>
                <Link className="btn btn-light btn-sm text-success fw-semibold" to="/register">
                  Register
                </Link>
              </div>
            )}
          </div>
        </div>
      </div>
    </nav>
  );
}

export default Navbar;
