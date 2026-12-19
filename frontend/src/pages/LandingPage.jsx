import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';

import { formatRole } from '../constants/materials';

const CATEGORIES = [
  { code: 'WOOD', label: 'Wood & Pallets', icon: 'bi-tree' },
  { code: 'METAL', label: 'Metals & Truss', icon: 'bi-nut' },
  { code: 'PACKAGING', label: 'Packaging & Cartons', icon: 'bi-box-seam' },
  { code: 'TEXTILES', label: 'Textiles & Canvas', icon: 'bi-scissors' },
  { code: 'FIXTURES', label: 'Fixtures & Shelving', icon: 'bi-grid-3x3-gap' },
  { code: 'PLASTICS', label: 'Reusable Plastics', icon: 'bi-layers' },
];

const ROLES = [
  {
    title: 'Organization (Supplier & Buyer)',
    icon: 'bi-buildings',
    description:
      'One organization account to post surplus materials (as supplier), request stock from partner listings (as buyer), negotiate offers, and confirm handovers.',
    actionLabel: 'Organization Sign In',
    actionPath: '/login',
    actionBtnClass: 'btn-outline-success',
  },
  {
    title: 'Network Verifier (Reviewer)',
    icon: 'bi-shield-check',
    description:
      'Independent reviewer overseeing flagged listings, disputed handover quantities, pending business verifications, and circularity reports.',
    actionLabel: 'Reviewer Login',
    actionPath: '/reviewer/login',
    actionBtnClass: 'btn-outline-dark',
  },
];

function LandingPage() {
  const { isAuthenticated, user } = useAuth();
  const [health, setHealth] = useState(null);

  useEffect(() => {
    let active = true;
    api.get('/health')
      .then((res) => {
        if (active) setHealth(res.data);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="container py-5">
      <div className="p-4 p-md-5 reloop-hero mb-5">
        <div className="row align-items-center g-4">
          <div className="col-lg-8">
            <div className="d-flex gap-2 mb-2">
              <span className="badge bg-success-subtle text-success border border-success-subtle">
                SDG 12 – Responsible Consumption
              </span>
              <span className="badge bg-primary-subtle text-primary border border-primary-subtle">
                SDG 9 – Industry & Infrastructure
              </span>
            </div>
            <h1 className="display-5 fw-bold mb-2">ReLoop Market</h1>
            <p className="lead text-secondary mb-4">
              Give reusable materials a second life through trusted local exchange.
              Every organization uses one login to both supply surplus materials and request resources from partner organizations, under independent verifier oversight.
            </p>
            {isAuthenticated ? (
              <div className="d-flex flex-wrap gap-2">
                <Link to="/dashboard" className="btn btn-success px-4">
                  <i className="bi bi-speedometer2 me-2"></i>
                  Open {formatRole(user.role)} Dashboard
                </Link>
                <Link to="/marketplace" className="btn btn-outline-success px-4">
                  <i className="bi bi-search me-2"></i>
                  Browse Listings
                </Link>
              </div>
            ) : (
              <div className="d-flex flex-wrap gap-2">
                <Link to="/login" className="btn btn-success px-4">
                  <i className="bi bi-buildings me-2"></i>
                  Organization Sign In
                </Link>
                <Link to="/reviewer/login" className="btn btn-dark px-4">
                  <i className="bi bi-shield-check me-2"></i>
                  Reviewer Login
                </Link>
                <Link to="/register" className="btn btn-outline-success px-4">
                  <i className="bi bi-building-add me-2"></i>
                  Register
                </Link>
              </div>
            )}
          </div>
          <div className="col-lg-4">
            <div className="card border-0 reloop-status-card">
              <div className="card-body">
                <h6 className="text-muted text-uppercase small fw-bold mb-3">Platform Status</h6>
                {health ? (
                  <>
                    <div className="d-flex align-items-center gap-2 text-success fw-semibold mb-2">
                      <span className="reloop-live-dot" aria-hidden="true"></span>
                      <span>API {health.status} • MySQL {health.database}</span>
                    </div>
                    <div className="small text-secondary">
                      Registered Users: <strong>{health.seedCounts?.users ?? 0}</strong>
                      <br />
                      Material Listings: <strong>{health.seedCounts?.materialListings ?? 0}</strong>
                    </div>
                  </>
                ) : (
                  <div className="small text-muted">Connecting to marketplace API...</div>
                )}
                <hr />
                <p className="small text-muted mb-0">
                  Educational circular-economy prototype. Hazardous or restricted materials are prohibited.
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>

      <h5 className="fw-bold mb-3">Account Types</h5>
      <div className="row g-3 mb-5">
        {ROLES.map((r) => (
          <div className="col-md-6" key={r.title}>
            <div className="card h-100 border-0 reloop-hover-card">
              <div className="card-body d-flex flex-column justify-content-between p-4">
                <div>
                  <span className={`reloop-icon-badge mb-3 ${r.actionPath === '/reviewer/login' ? 'reloop-icon-badge-dark' : ''}`}>
                    <i className={`bi ${r.icon}`}></i>
                  </span>
                  <h6 className="fw-bold mb-1">{r.title}</h6>
                  <p className="text-muted small mb-3">{r.description}</p>
                </div>
                {!isAuthenticated && (
                  <div>
                    <Link to={r.actionPath} className={`btn btn-sm ${r.actionBtnClass}`}>
                      {r.actionLabel} →
                    </Link>
                  </div>
                )}
              </div>
            </div>
          </div>
        ))}
      </div>

      <h5 className="fw-bold mb-3">Supported Reusable Material Categories</h5>
      <div className="row g-3">
        {CATEGORIES.map((cat) => (
          <div className="col-sm-6 col-md-4 col-lg-2" key={cat.code}>
            <div className="card h-100 text-center border-0 reloop-hover-card">
              <div className="card-body py-3">
                <span className="reloop-icon-badge mx-auto mb-2">
                  <i className={`bi ${cat.icon}`}></i>
                </span>
                <div className="fw-semibold small">{cat.label}</div>
                <div className="text-muted" style={{ fontSize: '0.75rem' }}>{cat.code}</div>
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

export default LandingPage;
