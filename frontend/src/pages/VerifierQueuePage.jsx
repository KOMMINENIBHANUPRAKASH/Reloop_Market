import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api from '../services/api';
import { formatDateTime, resolveImageUrl } from '../constants/materials';

const FLAG_BADGE = {
  OPEN: 'bg-danger',
  UNDER_REVIEW: 'bg-warning text-dark',
  DISMISSED: 'bg-secondary',
  RESOLVED_REMOVED: 'bg-dark',
};

function VerifierQueuePage() {
  const [activeTab, setActiveTab] = useState('DISPUTES');
  const [flags, setFlags] = useState([]);
  const [disputes, setDisputes] = useState([]);
  const [pendingProfiles, setPendingProfiles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionMsg, setActionMsg] = useState('');
  const [actionError, setActionError] = useState('');

  const [flagNotes, setFlagNotes] = useState({});
  const [disputeForms, setDisputeForms] = useState({});
  const [submittingId, setSubmittingId] = useState(null);

  const loadQueue = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [flagsRes, disputesRes, profilesRes] = await Promise.all([
        api.get('/verifier/flags'),
        api.get('/verifier/disputes'),
        api.get('/verifier/profiles/pending'),
      ]);
      setFlags(flagsRes.data);
      setDisputes(disputesRes.data);
      setPendingProfiles(profilesRes.data);

      const initialDisputes = {};
      disputesRes.data.forEach((d) => {
        initialDisputes[d.id] = {
          verifiedQty: String(d.handoverProof?.buyerQty ?? d.agreedQty ?? ''),
          resolutionNotes: '',
        };
      });
      setDisputeForms(initialDisputes);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load reviewer queue.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadQueue();
  }, [loadQueue]);

  const handleReviewFlag = async (flagId, decision) => {
    setActionMsg('');
    setActionError('');
    setSubmittingId(`flag-${flagId}`);
    try {
      const { data } = await api.patch(`/verifier/flags/${flagId}`, {
        decision,
        resolutionNotes: (flagNotes[flagId] || '').trim() || null,
      });
      setActionMsg(data.message || `Flag #${flagId} updated.`);
      await loadQueue();
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to review flag.');
    } finally {
      setSubmittingId(null);
    }
  };

  const handleResolveDispute = async (exchangeId, action) => {
    setActionMsg('');
    setActionError('');
    const formState = disputeForms[exchangeId] || {};
    if (!formState.resolutionNotes || !formState.resolutionNotes.trim()) {
      setActionError(`Resolution notes are required for Exchange #${exchangeId}.`);
      return;
    }

    const payload = {
      action,
      resolutionNotes: formState.resolutionNotes.trim(),
    };
    if (action === 'VERIFY') {
      const qty = Number(formState.verifiedQty);
      if (!qty || qty <= 0) {
        setActionError(`Verified quantity must be positive for Exchange #${exchangeId}.`);
        return;
      }
      payload.verifiedQty = qty;
    }

    setSubmittingId(`dispute-${exchangeId}`);
    try {
      const { data } = await api.post(`/verifier/exchanges/${exchangeId}/resolve`, payload);
      setActionMsg(data.message || `Exchange #${exchangeId} resolved.`);
      await loadQueue();
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to resolve dispute.');
    } finally {
      setSubmittingId(null);
    }
  };

  const handleProfileDecision = async (profileId, status) => {
    setActionMsg('');
    setActionError('');
    setSubmittingId(`profile-${profileId}`);
    try {
      await api.patch(`/verifier/profiles/${profileId}/verify`, { status });
      setActionMsg(`Business profile #${profileId} updated to ${status}.`);
      await loadQueue();
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to update organization status.');
    } finally {
      setSubmittingId(null);
    }
  };

  const openFlagsCount = flags.filter((f) => f.status === 'OPEN' || f.status === 'UNDER_REVIEW').length;

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h2 className="fw-bold mb-1">Reviewer Queue</h2>
          <p className="text-muted small mb-0">
            Resolve disputed handover quantities, review flagged listings, and verify partner organizations.
          </p>
        </div>
        <Link to="/circularity" className="btn btn-outline-success btn-sm">
          View Circularity Totals
        </Link>
      </div>

      <ul className="nav nav-tabs mb-3">
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link ${activeTab === 'DISPUTES' ? 'active fw-bold' : ''}`}
            onClick={() => setActiveTab('DISPUTES')}
          >
            Disputed Handovers
            <span className="badge bg-warning text-dark ms-2">{disputes.length}</span>
          </button>
        </li>
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link ${activeTab === 'FLAGS' ? 'active fw-bold' : ''}`}
            onClick={() => setActiveTab('FLAGS')}
          >
            Flagged Listings
            <span className="badge bg-danger ms-2">{openFlagsCount}</span>
          </button>
        </li>
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link ${activeTab === 'PROFILES' ? 'active fw-bold' : ''}`}
            onClick={() => setActiveTab('PROFILES')}
          >
            Organization Verifications
            <span className="badge bg-primary ms-2">{pendingProfiles.length}</span>
          </button>
        </li>
      </ul>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {actionMsg && <div className="alert alert-success py-2 small">{actionMsg}</div>}
      {actionError && <div className="alert alert-danger py-2 small">{actionError}</div>}

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-success" role="status"></div>
        </div>
      ) : (
        <>
          {activeTab === 'DISPUTES' && (
            disputes.length === 0 ? (
              <div className="card border-0 shadow-sm text-center py-5">
                <div className="card-body">
                  <i className="bi bi-check2-circle fs-1 text-success d-block mb-2"></i>
                  <h5 className="fw-bold">No disputed exchanges awaiting review</h5>
                  <p className="text-muted small mb-0">
                    Handovers with mismatched supplier/buyer quantities appear here automatically.
                  </p>
                </div>
              </div>
            ) : (
              <div className="row g-3">
                {disputes.map((ex) => {
                  const hp = ex.handoverProof;
                  const form = disputeForms[ex.id] || { verifiedQty: '', resolutionNotes: '' };
                  return (
                    <div className="col-12" key={ex.id}>
                      <div className="card border-0 shadow-sm border-start border-danger border-4">
                        <div className="card-body">
                          <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
                            <div>
                              <span className="badge bg-danger me-2">DISPUTED</span>
                              <span className="fw-bold">Exchange #{ex.id}</span> —{' '}
                              <Link to={`/listings/${ex.listingId}`} className="fw-bold text-decoration-none">
                                {ex.listingTitle}
                              </Link>
                              <div className="small text-muted mt-1">
                                Supplier: <strong>{ex.supplierOrganizationName}</strong> | Buyer:{' '}
                                <strong>{ex.buyerOrganizationName}</strong> | Agreed Qty:{' '}
                                <strong>{ex.agreedQty} {ex.listingUnit}</strong>
                              </div>
                            </div>
                            <span className="small text-muted">
                              Pickup Slot: {formatDateTime(ex.pickupSlot)}
                            </span>
                          </div>

                          <div className="row g-2 small mb-3">
                            <div className="col-md-6">
                              <div className="p-2 bg-light rounded border">
                                <div className="fw-semibold">Supplier Confirmed</div>
                                <div className="fs-6 fw-bold text-primary">
                                  {hp?.supplierQty} {ex.listingUnit}
                                </div>
                                <div className="text-muted">{hp?.supplierNotes || 'No notes provided'}</div>
                              </div>
                            </div>
                            <div className="col-md-6">
                              <div className="p-2 bg-light rounded border">
                                <div className="fw-semibold">Buyer Confirmed</div>
                                <div className="fs-6 fw-bold text-warning-emphasis">
                                  {hp?.buyerQty} {ex.listingUnit}
                                </div>
                                <div className="text-muted">{hp?.buyerNotes || 'No notes provided'}</div>
                              </div>
                            </div>
                          </div>

                          {hp?.proofUrl && (
                            <div className="mb-3">
                              <div className="small fw-semibold text-muted mb-1">Attached Proof</div>
                              <img
                                src={resolveImageUrl(hp.proofUrl)}
                                alt="Dispute proof"
                                className="rounded border"
                                style={{ maxHeight: '140px', objectFit: 'cover' }}
                              />
                            </div>
                          )}

                          <div className="row g-2 align-items-end bg-body-tertiary p-3 rounded border">
                            <div className="col-md-3">
                              <label className="form-label small fw-semibold mb-1">
                                Final Verified Qty ({ex.listingUnit})
                              </label>
                              <input
                                type="number"
                                step="0.001"
                                min="0.001"
                                className="form-control form-control-sm"
                                value={form.verifiedQty}
                                onChange={(e) =>
                                  setDisputeForms((prev) => ({
                                    ...prev,
                                    [ex.id]: { ...form, verifiedQty: e.target.value },
                                  }))
                                }
                              />
                            </div>
                            <div className="col-md-5">
                              <label className="form-label small fw-semibold mb-1">
                                Reviewer Resolution Notes *
                              </label>
                              <input
                                type="text"
                                className="form-control form-control-sm"
                                placeholder="Document scale/inspection evidence and rationale..."
                                value={form.resolutionNotes}
                                onChange={(e) =>
                                  setDisputeForms((prev) => ({
                                    ...prev,
                                    [ex.id]: { ...form, resolutionNotes: e.target.value },
                                  }))
                                }
                              />
                            </div>
                            <div className="col-md-4 d-flex gap-2">
                              <button
                                type="button"
                                className="btn btn-success btn-sm flex-grow-1"
                                disabled={submittingId === `dispute-${ex.id}`}
                                onClick={() => handleResolveDispute(ex.id, 'VERIFY')}
                              >
                                Verify Quantity
                              </button>
                              <button
                                type="button"
                                className="btn btn-outline-danger btn-sm"
                                disabled={submittingId === `dispute-${ex.id}`}
                                onClick={() => handleResolveDispute(ex.id, 'CANCEL_EXCHANGE')}
                              >
                                Cancel Exchange
                              </button>
                            </div>
                          </div>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )
          )}

          {activeTab === 'FLAGS' && (
            flags.length === 0 ? (
              <div className="card border-0 shadow-sm text-center py-5">
                <div className="card-body">
                  <i className="bi bi-shield-check fs-1 text-success d-block mb-2"></i>
                  <h5 className="fw-bold">No listing flags submitted</h5>
                </div>
              </div>
            ) : (
              <div className="row g-3">
                {flags.map((flag) => {
                  const isOpen = flag.status === 'OPEN' || flag.status === 'UNDER_REVIEW';
                  return (
                    <div className="col-12" key={flag.id}>
                      <div className="card border-0 shadow-sm">
                        <div className="card-body">
                          <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
                            <div>
                              <span className={`badge ${FLAG_BADGE[flag.status] || 'bg-secondary'} me-2`}>
                                {flag.status}
                              </span>
                              <span className="fw-bold">Flag #{flag.id}</span> on{' '}
                              <Link to={`/listings/${flag.listingId}`} className="fw-bold text-decoration-none">
                                {flag.listingTitle}
                              </Link>{' '}
                              <span className="badge bg-light text-dark border ms-1">
                                Listing: {flag.listingStatus}
                              </span>
                            </div>
                            <span className="small text-muted">
                              Reported {formatDateTime(flag.createdAt)} by {flag.reporterName}
                            </span>
                          </div>

                          <div className="small mb-2">
                            <strong>Reason:</strong> {flag.reason}
                            {flag.details && <div className="text-muted mt-1">{flag.details}</div>}
                          </div>

                          {isOpen ? (
                            <div className="row g-2 align-items-center bg-body-tertiary p-2 rounded border">
                              <div className="col-md-7">
                                <input
                                  type="text"
                                  className="form-control form-control-sm"
                                  placeholder="Optional moderation resolution note..."
                                  value={flagNotes[flag.id] || ''}
                                  onChange={(e) =>
                                    setFlagNotes((prev) => ({ ...prev, [flag.id]: e.target.value }))
                                  }
                                />
                              </div>
                              <div className="col-md-5 d-flex gap-2">
                                <button
                                  type="button"
                                  className="btn btn-outline-secondary btn-sm flex-grow-1"
                                  disabled={submittingId === `flag-${flag.id}`}
                                  onClick={() => handleReviewFlag(flag.id, 'DISMISS')}
                                >
                                  Dismiss Flag
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-danger btn-sm flex-grow-1"
                                  disabled={submittingId === `flag-${flag.id}`}
                                  onClick={() => handleReviewFlag(flag.id, 'REMOVE_LISTING')}
                                >
                                  Remove Listing
                                </button>
                              </div>
                            </div>
                          ) : (
                            <div className="small text-muted border-top pt-2">
                              Reviewed by <strong>{flag.reviewerName || 'Reviewer'}</strong> at{' '}
                              {formatDateTime(flag.reviewedAt)}
                              {flag.resolutionNotes ? ` — ${flag.resolutionNotes}` : ''}
                            </div>
                          )}
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>
            )
          )}

          {activeTab === 'PROFILES' && (
            <div className="card border-0 shadow-sm">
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
                                  disabled={submittingId === `profile-${p.id}`}
                                  onClick={() => handleProfileDecision(p.id, 'VERIFIED')}
                                >
                                  Verify
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-outline-danger btn-sm"
                                  disabled={submittingId === `profile-${p.id}`}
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
          )}
        </>
      )}
    </div>
  );
}

export default VerifierQueuePage;
