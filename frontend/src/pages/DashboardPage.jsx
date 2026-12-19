import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import { formatCategory, formatDateTime, formatRole } from '../constants/materials';

const REQUEST_STATUS_BADGE = {
  PENDING: 'bg-warning text-dark',
  COUNTERED: 'bg-info text-dark',
  ACCEPTED: 'bg-success',
  REJECTED: 'bg-danger',
  CANCELLED: 'bg-secondary',
};

function DashboardPage() {
  const { user, businessProfile } = useAuth();
  const [summary, setSummary] = useState(null);

  // Organization sections
  const [myListings, setMyListings] = useState([]);
  const [myOutgoingRequests, setMyOutgoingRequests] = useState([]);
  const [myIncomingRequests, setMyIncomingRequests] = useState([]);

  // Verifier moderation & report sections
  const [pendingProfiles, setPendingProfiles] = useState([]);
  const [openFlags, setOpenFlags] = useState([]);
  const [disputes, setDisputes] = useState([]);

  const [loading, setLoading] = useState(true);
  const [actionMsg, setActionMsg] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    try {
      const { data } = await api.get('/dashboard/summary');
      setSummary(data);

      if (user?.role === 'ORGANIZATION') {
        const [listingsRes, outgoingRes, incomingRes] = await Promise.all([
          api.get('/material-listings', { params: { mineOnly: true, size: 6, sort: 'newest' } }),
          api.get('/exchange-requests/outgoing'),
          api.get('/exchange-requests/incoming'),
        ]);
        setMyListings(listingsRes.data?.content || []);
        setMyOutgoingRequests(outgoingRes.data || []);
        setMyIncomingRequests(incomingRes.data || []);
      } else if (user?.role === 'VERIFIER') {
        const [profilesRes, flagsRes, disputesRes] = await Promise.all([
          api.get('/verifier/profiles/pending'),
          api.get('/verifier/flags'),
          api.get('/verifier/disputes'),
        ]);
        setPendingProfiles(profilesRes.data || []);
        setOpenFlags((flagsRes.data || []).filter((f) => f.status === 'OPEN' || f.status === 'UNDER_REVIEW'));
        setDisputes(disputesRes.data || []);
      }
    } catch {
      // handled cleanly in UI
    } finally {
      setLoading(false);
    }
  }, [user?.role]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const handleProfileDecision = async (profileId, status) => {
    try {
      await api.patch(`/verifier/profiles/${profileId}/verify`, { status });
      setActionMsg(`Business profile #${profileId} marked ${status}.`);
      loadDashboard();
    } catch (err) {
      setActionMsg(err.response?.data?.message || 'Unable to update verification status.');
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
        <div>
          <h2 className="fw-bold mb-1">{formatRole(user?.role)} Dashboard</h2>
          <p className="text-muted mb-0">
            Welcome, <strong>{user?.name}</strong> — {businessProfile?.organizationName}{' '}
            <span className={`badge ms-1 ${businessProfile?.verificationStatus === 'VERIFIED' ? 'bg-success' : businessProfile?.verificationStatus === 'REJECTED' ? 'bg-danger' : 'bg-warning text-dark'}`}>
              {businessProfile?.verificationStatus}
            </span>
          </p>
        </div>
        <div className="d-flex flex-wrap gap-2">
          {user?.role === 'ORGANIZATION' && (
            <Link to="/listings/new" className="btn btn-success btn-sm">
              <i className="bi bi-plus-circle me-1"></i>
              Post Material
            </Link>
          )}
          <Link to="/circularity" className="btn btn-outline-success btn-sm">
            <i className="bi bi-bar-chart-line me-1"></i>
            Reports
          </Link>
          <Link to="/notifications" className="btn btn-outline-secondary btn-sm">
            <i className="bi bi-bell me-1"></i>
            Notifications
          </Link>
          <Link to="/profile" className="btn btn-outline-secondary btn-sm">
            <i className="bi bi-building-gear me-1"></i>
            Profile
          </Link>
        </div>
      </div>

      {actionMsg && (
        <div className="alert alert-info alert-dismissible fade show py-2 small" role="alert">
          {actionMsg}
          <button type="button" className="btn-close" onClick={() => setActionMsg('')}></button>
        </div>
      )}

      {loading ? (
        <div className="text-center py-4">
          <div className="spinner-border text-success" role="status"></div>
        </div>
      ) : (
        <>
          {user?.role === 'ORGANIZATION' && (
            <>
              <div className="row g-3 mb-4">
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">My Listings (As Supplier)</div>
                      <div className="display-6 fw-bold text-success">{summary?.myListings ?? 0}</div>
                      <div className="small text-secondary">Active: {summary?.activeListings ?? 0}</div>
                    </div>
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">Incoming Requests</div>
                      <div className="display-6 fw-bold text-primary">{summary?.incomingRequests ?? 0}</div>
                      <Link to="/requests?tab=incoming" className="small text-decoration-none">
                        Respond as supplier →
                      </Link>
                    </div>
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">My Requests (As Buyer)</div>
                      <div className="display-6 fw-bold text-info-emphasis">{summary?.outgoingRequests ?? 0}</div>
                      <Link to="/requests?tab=outgoing" className="small text-decoration-none">
                        Track buyer offers →
                      </Link>
                    </div>
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">Other Orgs&apos; Listings</div>
                      <div className="display-6 fw-bold text-dark">{summary?.availableListings ?? 0}</div>
                      <Link to="/marketplace" className="small text-decoration-none">
                        Browse &amp; request →
                      </Link>
                    </div>
                  </div>
                </div>
              </div>

              <div className="row g-4">
                {/* Section 1: My listings (as supplier) */}
                <div className="col-lg-6">
                  <div className="card border-0 shadow-sm h-100">
                    <div className="card-header bg-white d-flex justify-content-between align-items-center py-3">
                      <div>
                        <h5 className="fw-bold mb-0">My listings (as supplier)</h5>
                        <div className="small text-muted">
                          Manage surplus materials you offer and respond to incoming requests ({myIncomingRequests.length}).
                        </div>
                      </div>
                      <Link to="/listings/new" className="btn btn-success btn-sm text-nowrap flex-shrink-0">
                        <i className="bi bi-plus-lg me-1"></i>New Listing
                      </Link>
                    </div>
                    <div className="card-body p-0">
                      {myListings.length === 0 ? (
                        <div className="p-4 text-center text-muted small">
                          Your organization has not posted any listings yet.{' '}
                          <Link to="/listings/new">Post your first reusable material listing</Link>.
                        </div>
                      ) : (
                        <div className="table-responsive">
                          <table className="table table-sm table-hover align-middle mb-0 small">
                            <thead className="table-light">
                              <tr>
                                <th>Material</th>
                                <th>Available</th>
                                <th>Status</th>
                                <th className="text-end">Actions</th>
                              </tr>
                            </thead>
                            <tbody>
                              {myListings.map((item) => (
                                <tr key={item.id}>
                                  <td>
                                    <Link to={`/listings/${item.id}`} className="fw-semibold text-decoration-none">
                                      {item.title}
                                    </Link>
                                    <div className="text-muted" style={{ fontSize: '0.75rem' }}>
                                      {formatCategory(item.category)}
                                    </div>
                                  </td>
                                  <td>
                                    <strong>{item.availableQuantity}</strong> / {item.quantity} {item.unit}
                                  </td>
                                  <td>
                                    <span className={`badge ${item.status === 'ACTIVE' ? 'bg-success' : 'bg-secondary'}`}>
                                      {item.status}
                                    </span>
                                  </td>
                                  <td className="text-end">
                                    <div className="d-inline-flex gap-1">
                                      <Link to={`/listings/${item.id}`} className="btn btn-outline-success btn-sm py-0">
                                        View
                                      </Link>
                                      {item.editable && (
                                        <Link to={`/listings/${item.id}/edit`} className="btn btn-outline-secondary btn-sm py-0">
                                          Edit
                                        </Link>
                                      )}
                                    </div>
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      )}
                    </div>
                    <div className="card-footer bg-white d-flex justify-content-between align-items-center small">
                      <Link to="/requests?tab=incoming" className="text-decoration-none fw-semibold">
                        Incoming buyer requests ({myIncomingRequests.length}) →
                      </Link>
                      <Link to="/exchanges" className="text-decoration-none text-secondary">
                        Exchanges &amp; Handovers →
                      </Link>
                    </div>
                  </div>
                </div>

                {/* Section 2: My requests (as buyer) */}
                <div className="col-lg-6">
                  <div className="card border-0 shadow-sm h-100">
                    <div className="card-header bg-white d-flex justify-content-between align-items-center py-3">
                      <div>
                        <h5 className="fw-bold mb-0">My requests (as buyer)</h5>
                        <div className="small text-muted">
                          Material requests your organization submitted to other suppliers.
                        </div>
                      </div>
                      <Link to="/marketplace" className="btn btn-outline-success btn-sm text-nowrap flex-shrink-0">
                        Browse Marketplace
                      </Link>
                    </div>
                    <div className="card-body p-0">
                      {myOutgoingRequests.length === 0 ? (
                        <div className="p-4 text-center text-muted small">
                          No outgoing buyer requests yet.{' '}
                          <Link to="/marketplace">Browse another organization&apos;s listing</Link> to submit a request.
                        </div>
                      ) : (
                        <div className="table-responsive">
                          <table className="table table-sm table-hover align-middle mb-0 small">
                            <thead className="table-light">
                              <tr>
                                <th>Listing &amp; Supplier</th>
                                <th>Qty</th>
                                <th>Status</th>
                                <th className="text-end">Turn</th>
                              </tr>
                            </thead>
                            <tbody>
                              {myOutgoingRequests.slice(0, 6).map((req) => (
                                <tr key={req.id}>
                                  <td>
                                    <Link to={`/listings/${req.listingId}`} className="fw-semibold text-decoration-none">
                                      {req.listingTitle}
                                    </Link>
                                    <div className="text-muted" style={{ fontSize: '0.75rem' }}>
                                      Supplier: {req.supplierOrganizationName}
                                    </div>
                                  </td>
                                  <td>
                                    <strong>{req.requestedQty}</strong> {req.listingUnit}
                                  </td>
                                  <td>
                                    <span className={`badge ${REQUEST_STATUS_BADGE[req.status] || 'bg-secondary'}`}>
                                      {req.status}
                                    </span>
                                  </td>
                                  <td className="text-end">
                                    {req.pendingActorRole === 'BUYER' ? (
                                      <Link to="/requests?tab=outgoing" className="badge bg-danger text-decoration-none">
                                        Your Turn
                                      </Link>
                                    ) : (
                                      <span className="text-muted">{req.pendingActorRole}</span>
                                    )}
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      )}
                    </div>
                    <div className="card-footer bg-white d-flex justify-content-between align-items-center small">
                      <Link to="/requests?tab=outgoing" className="text-decoration-none fw-semibold">
                        Manage all buyer requests ({myOutgoingRequests.length}) →
                      </Link>
                      <Link to="/exchanges" className="text-decoration-none text-secondary">
                        Schedule Pickup →
                      </Link>
                    </div>
                  </div>
                </div>
              </div>
            </>
          )}

          {user?.role === 'VERIFIER' && (
            <>
              <div className="row g-3 mb-4">
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">Open Listing Flags</div>
                      <div className="display-6 fw-bold text-danger">{summary?.openFlags ?? 0}</div>
                    </div>
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">Disputed Handovers</div>
                      <div className="display-6 fw-bold text-warning">{summary?.disputedExchanges ?? 0}</div>
                    </div>
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">Verified Exchanged Qty</div>
                      <div className="display-6 fw-bold text-success">{summary?.verifiedExchangedQuantity ?? 0}</div>
                    </div>
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="card border-0 reloop-kpi-card reloop-hover-card h-100">
                    <div className="card-body">
                      <div className="text-muted small">Pending Organizations</div>
                      <div className="display-6 fw-bold text-primary">{summary?.pendingProfiles ?? 0}</div>
                    </div>
                  </div>
                </div>
              </div>

              <div className="row g-4">
                {/* Verifier Section 1: Moderation Queue */}
                <div className="col-lg-7">
                  <div className="card border-0 shadow-sm mb-4">
                    <div className="card-header bg-white d-flex justify-content-between align-items-center py-3">
                      <div>
                        <h5 className="fw-bold mb-0">Moderation Queue</h5>
                        <div className="small text-muted">
                          Active disputes ({disputes.length}) and open listing flags ({openFlags.length})
                        </div>
                      </div>
                      <Link to="/verifier" className="btn btn-success btn-sm text-nowrap flex-shrink-0">
                        Open Full Moderation Queue
                      </Link>
                    </div>
                    <div className="card-body">
                      <h6 className="fw-bold small text-uppercase text-muted mb-2">
                        Disputed Handovers ({disputes.length})
                      </h6>
                      {disputes.length === 0 ? (
                        <p className="text-muted small">No disputed handovers awaiting review.</p>
                      ) : (
                        <ul className="list-group list-group-flush border rounded mb-3 small">
                          {disputes.slice(0, 3).map((d) => (
                            <li key={d.id} className="list-group-item d-flex justify-content-between align-items-center">
                              <div>
                                <span className="badge bg-danger me-2">DISPUTED</span>
                                <strong>Exchange #{d.id}</strong> — {d.listingTitle}
                                <div className="text-muted">
                                  Supplier: {d.handoverProof?.supplierQty} vs Buyer: {d.handoverProof?.buyerQty} {d.listingUnit}
                                </div>
                              </div>
                              <Link to="/verifier" className="btn btn-outline-danger btn-sm">Resolve</Link>
                            </li>
                          ))}
                        </ul>
                      )}

                      <h6 className="fw-bold small text-uppercase text-muted mb-2">
                        Flagged Listings ({openFlags.length})
                      </h6>
                      {openFlags.length === 0 ? (
                        <p className="text-muted small mb-0">No open listing flags.</p>
                      ) : (
                        <ul className="list-group list-group-flush border rounded small mb-0">
                          {openFlags.slice(0, 3).map((f) => (
                            <li key={f.id} className="list-group-item d-flex justify-content-between align-items-center">
                              <div>
                                <span className="badge bg-warning text-dark me-2">{f.status}</span>
                                <strong>{f.listingTitle}</strong> — {f.reason}
                                <div className="text-muted">{formatDateTime(f.createdAt)}</div>
                              </div>
                              <Link to="/verifier" className="btn btn-outline-secondary btn-sm">Review</Link>
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  </div>

                  <div className="card border-0 shadow-sm">
                    <div className="card-header bg-white fw-bold">
                      Pending Organization Verifications ({pendingProfiles.length})
                    </div>
                    <div className="card-body">
                      {pendingProfiles.length === 0 ? (
                        <p className="text-muted small mb-0">No pending business profiles right now.</p>
                      ) : (
                        <div className="table-responsive">
                          <table className="table table-sm align-middle mb-0">
                            <thead>
                              <tr>
                                <th>Organization</th>
                                <th>Type</th>
                                <th>Service Area</th>
                                <th>Actions</th>
                              </tr>
                            </thead>
                            <tbody>
                              {pendingProfiles.map((p) => (
                                <tr key={p.id}>
                                  <td className="fw-semibold">{p.organizationName}</td>
                                  <td>{p.businessType}</td>
                                  <td>{p.serviceArea} {p.areaCode ? `(${p.areaCode})` : ''}</td>
                                  <td>
                                    <div className="d-flex gap-2">
                                      <button
                                        type="button"
                                        className="btn btn-success btn-sm"
                                        onClick={() => handleProfileDecision(p.id, 'VERIFIED')}
                                      >
                                        Verify
                                      </button>
                                      <button
                                        type="button"
                                        className="btn btn-outline-danger btn-sm"
                                        onClick={() => handleProfileDecision(p.id, 'REJECTED')}
                                      >
                                        Reject
                                      </button>
                                    </div>
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      )}
                    </div>
                  </div>
                </div>

                {/* Verifier Section 2: Reports */}
                <div className="col-lg-5">
                  <div className="card border-0 shadow-sm h-100">
                    <div className="card-header bg-white d-flex justify-content-between align-items-center py-3">
                      <div>
                        <h5 className="fw-bold mb-0">Circularity Reports</h5>
                        <div className="small text-muted">Network verification &amp; SDG activity metrics</div>
                      </div>
                      <Link to="/circularity" className="btn btn-outline-success btn-sm text-nowrap flex-shrink-0">
                        Open Reports
                      </Link>
                    </div>
                    <div className="card-body">
                      <div className="row g-2 mb-3 text-center small">
                        <div className="col-6">
                          <div className="p-3 bg-light rounded border">
                            <div className="text-muted">Listed Material Qty</div>
                            <div className="fs-4 fw-bold text-primary">{summary?.listedQuantity ?? 0}</div>
                          </div>
                        </div>
                        <div className="col-6">
                          <div className="p-3 bg-light rounded border">
                            <div className="text-muted">Reserved / In-Progress</div>
                            <div className="fs-4 fw-bold text-dark">{summary?.reservedQuantity ?? 0}</div>
                          </div>
                        </div>
                        <div className="col-6">
                          <div className="p-3 bg-success-subtle rounded border border-success-subtle">
                            <div className="text-muted">Verified Exchanged Qty</div>
                            <div className="fs-4 fw-bold text-success">{summary?.verifiedExchangedQuantity ?? 0}</div>
                          </div>
                        </div>
                        <div className="col-6">
                          <div className="p-3 bg-light rounded border">
                            <div className="text-muted">Verified Exchanges</div>
                            <div className="fs-4 fw-bold text-success">{summary?.verifiedExchanges ?? 0}</div>
                          </div>
                        </div>
                      </div>
                      <p className="small text-muted">
                        Inspect category breakdowns, period trends, filterable exchange ledgers, and export verified circularity CSV reports.
                      </p>
                      <div className="d-grid gap-2">
                        <Link to="/circularity" className="btn btn-success btn-sm">
                          <i className="bi bi-bar-chart-line me-1"></i>
                          View Circularity Dashboard &amp; Export CSV
                        </Link>
                        <Link to="/verifier" className="btn btn-outline-dark btn-sm">
                          <i className="bi bi-shield-check me-1"></i>
                          Go to Moderation Queue
                        </Link>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </>
          )}
        </>
      )}
    </div>
  );
}

export default DashboardPage;
