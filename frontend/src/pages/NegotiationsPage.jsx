import React, { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import { formatDateTime } from '../constants/materials';

const STATUS_BADGE = {
  PENDING: 'bg-warning text-dark',
  COUNTERED: 'bg-info text-dark',
  ACCEPTED: 'bg-success',
  REJECTED: 'bg-danger',
  CANCELLED: 'bg-secondary',
};

const ACTION_BADGE = {
  REQUESTED: 'bg-primary',
  COUNTERED: 'bg-info text-dark',
  ACCEPTED: 'bg-success',
  REJECTED: 'bg-danger',
  CANCELLED: 'bg-secondary',
};

function NegotiationsPage() {
  const { user, businessProfile } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const initialTab = searchParams.get('tab') === 'outgoing' ? 'outgoing' : 'incoming';

  const [roleTab, setRoleTab] = useState(initialTab);
  const [incomingRequests, setIncomingRequests] = useState([]);
  const [outgoingRequests, setOutgoingRequests] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [filterTab, setFilterTab] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionMsg, setActionMsg] = useState('');
  const [actionError, setActionError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [showCounterForm, setShowCounterForm] = useState(false);
  const [counterQty, setCounterQty] = useState('');
  const [counterTerms, setCounterTerms] = useState('');
  const [counterNote, setCounterNote] = useState('');
  const [decisionNote, setDecisionNote] = useState('');

  const loadAllRequests = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [inRes, outRes] = await Promise.all([
        api.get('/exchange-requests/incoming'),
        api.get('/exchange-requests/outgoing'),
      ]);
      const inList = inRes.data || [];
      const outList = outRes.data || [];
      setIncomingRequests(inList);
      setOutgoingRequests(outList);
      setSelectedId((prev) => {
        const activeList = roleTab === 'incoming' ? inList : outList;
        if (prev && activeList.some((r) => r.id === prev)) return prev;
        return activeList[0]?.id || null;
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load exchange requests.');
    } finally {
      setLoading(false);
    }
  }, [roleTab]);

  useEffect(() => {
    loadAllRequests();
  }, [loadAllRequests]);

  const handleSwitchRoleTab = (nextTab) => {
    setRoleTab(nextTab);
    setSearchParams({ tab: nextTab });
    setFilterTab('ALL');
    setShowCounterForm(false);
    setActionMsg('');
    setActionError('');
    const list = nextTab === 'incoming' ? incomingRequests : outgoingRequests;
    setSelectedId(list[0]?.id || null);
  };

  const isSupplierTab = roleTab === 'incoming';
  const expectedPendingForTab = isSupplierTab ? 'SUPPLIER' : 'BUYER';
  const requests = isSupplierTab ? incomingRequests : outgoingRequests;

  const filteredRequests = requests.filter((req) => {
    if (filterTab === 'ACTION_NEEDED') return req.pendingActorRole === expectedPendingForTab;
    if (filterTab === 'ACCEPTED') return req.status === 'ACCEPTED';
    if (filterTab === 'CLOSED') return req.status === 'REJECTED' || req.status === 'CANCELLED';
    return true;
  });

  const selected = requests.find((r) => r.id === selectedId) || filteredRequests[0] || null;
  const isSupplierOnSelected = selected
    ? (businessProfile?.id ? selected.supplierProfileId === businessProfile.id : selected.supplierUserId === user?.id)
    : false;
  const expectedActorForSelected = isSupplierOnSelected ? 'SUPPLIER' : 'BUYER';
  const isUsersTurn = selected && selected.pendingActorRole === expectedActorForSelected;
  const canBuyerCancel = selected && !isSupplierOnSelected && (selected.status === 'PENDING' || selected.status === 'COUNTERED');

  const handleDecision = async (action) => {
    if (!selected) return;
    setActionMsg('');
    setActionError('');

    const payload = { action, note: decisionNote.trim() || null };
    if (action === 'COUNTER') {
      const parsed = Number(counterQty);
      if (!parsed || parsed <= 0) {
        setActionError('Counter-offer quantity must be positive.');
        return;
      }
      payload.revisedQty = parsed;
      payload.proposedTerms = counterTerms.trim() || null;
      payload.note = counterNote.trim() || null;
    }

    setSubmitting(true);
    try {
      const { data } = await api.patch(`/exchange-requests/${selected.id}`, payload);
      setIncomingRequests((prev) => prev.map((r) => (r.id === data.id ? data : r)));
      setOutgoingRequests((prev) => prev.map((r) => (r.id === data.id ? data : r)));
      setSelectedId(data.id);
      setShowCounterForm(false);
      setCounterQty('');
      setCounterTerms('');
      setCounterNote('');
      setDecisionNote('');
      setActionMsg(data.message || `Action ${action} applied successfully.`);
    } catch (err) {
      setActionError(err.response?.data?.message || `Failed to execute ${action}.`);
    } finally {
      setSubmitting(false);
    }
  };

  const incomingActionNeeded = incomingRequests.filter((r) => r.pendingActorRole === 'SUPPLIER').length;
  const outgoingActionNeeded = outgoingRequests.filter((r) => r.pendingActorRole === 'BUYER').length;

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h2 className="fw-bold mb-1">Exchange Requests &amp; Negotiations</h2>
          <p className="text-muted small mb-0">
            Respond to incoming offers on your organization&apos;s listings (as supplier) and manage your outgoing buyer requests.
          </p>
        </div>
        <Link to="/marketplace" className="btn btn-outline-success btn-sm">
          Browse Marketplace
        </Link>
      </div>

      {/* Organization Mode Tabs: Supplier vs Buyer */}
      <ul className="nav nav-tabs mb-3">
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link ${roleTab === 'incoming' ? 'active fw-bold' : ''}`}
            onClick={() => handleSwitchRoleTab('incoming')}
          >
            Incoming Requests (As Supplier)
            <span className="badge bg-success ms-2">{incomingRequests.length}</span>
            {incomingActionNeeded > 0 && (
              <span className="badge bg-danger ms-1">{incomingActionNeeded} your turn</span>
            )}
          </button>
        </li>
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link ${roleTab === 'outgoing' ? 'active fw-bold' : ''}`}
            onClick={() => handleSwitchRoleTab('outgoing')}
          >
            My Requests (As Buyer)
            <span className="badge bg-primary ms-2">{outgoingRequests.length}</span>
            {outgoingActionNeeded > 0 && (
              <span className="badge bg-danger ms-1">{outgoingActionNeeded} your turn</span>
            )}
          </button>
        </li>
      </ul>

      <ul className="nav nav-pills mb-3 gap-1">
        {[
          { key: 'ALL', label: `All (${requests.length})` },
          {
            key: 'ACTION_NEEDED',
            label: `Action Needed (${requests.filter((r) => r.pendingActorRole === expectedPendingForTab).length})`,
          },
          { key: 'ACCEPTED', label: `Accepted (${requests.filter((r) => r.status === 'ACCEPTED').length})` },
          {
            key: 'CLOSED',
            label: `Closed (${requests.filter((r) => r.status === 'REJECTED' || r.status === 'CANCELLED').length})`,
          },
        ].map((tab) => (
          <li className="nav-item" key={tab.key}>
            <button
              type="button"
              className={`nav-link btn-sm ${filterTab === tab.key ? 'active bg-success' : 'text-dark bg-white border'}`}
              onClick={() => setFilterTab(tab.key)}
            >
              {tab.label}
            </button>
          </li>
        ))}
      </ul>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-success" role="status"></div>
        </div>
      ) : filteredRequests.length === 0 ? (
        <div className="card border-0 shadow-sm text-center py-5">
          <div className="card-body">
            <i className="bi bi-chat-square-text fs-1 text-muted d-block mb-2"></i>
            <h5 className="fw-bold">No requests in this view</h5>
            <p className="text-muted small mb-0">
              {isSupplierTab
                ? 'Incoming buyer requests for your organization’s material listings will appear here.'
                : 'Submit a material request from another organization’s listing in the Marketplace to start negotiating.'}
            </p>
          </div>
        </div>
      ) : (
        <div className="row g-3">
          <div className="col-lg-5">
            <div className="list-group shadow-sm">
              {filteredRequests.map((req) => {
                const active = selected?.id === req.id;
                const needsMe = req.pendingActorRole === expectedPendingForTab;
                return (
                  <button
                    key={req.id}
                    type="button"
                    className={`list-group-item list-group-item-action text-start ${active ? 'border-success bg-success-subtle text-dark' : ''}`}
                    onClick={() => {
                      setSelectedId(req.id);
                      setShowCounterForm(false);
                      setActionMsg('');
                      setActionError('');
                    }}
                  >
                    <div className="d-flex justify-content-between align-items-start gap-2">
                      <div className="fw-bold small">{req.listingTitle}</div>
                      <span className={`badge ${STATUS_BADGE[req.status] || 'bg-secondary'}`}>
                        {req.status}
                      </span>
                    </div>
                    <div className="small text-muted mt-1">
                      {isSupplierTab ? `Buyer: ${req.buyerOrganizationName}` : `Supplier: ${req.supplierOrganizationName}`}
                    </div>
                    <div className="d-flex justify-content-between align-items-center mt-1 small">
                      <span>
                        Proposed: <strong>{req.requestedQty} {req.listingUnit}</strong>
                      </span>
                      {needsMe && (
                        <span className="badge bg-danger-subtle text-danger border border-danger-subtle">
                          Your Turn
                        </span>
                      )}
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="col-lg-7">
            {selected && (
              <div className="card border-0 shadow-sm">
                <div className="card-body">
                  <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
                    <div>
                      <div className="small text-muted">
                        Request #{selected.id} • Acting as{' '}
                        <strong>{isSupplierOnSelected ? 'Supplier (Owner)' : 'Buyer (Requester)'}</strong>
                      </div>
                      <h5 className="fw-bold mb-1">
                        <Link to={`/listings/${selected.listingId}`} className="text-decoration-none">
                          {selected.listingTitle}
                        </Link>
                      </h5>
                      <div className="small text-secondary">
                        Supplier: <strong>{selected.supplierOrganizationName}</strong> • Buyer:{' '}
                        <strong>{selected.buyerOrganizationName}</strong>
                      </div>
                    </div>
                    <div className="text-end">
                      <span className={`badge ${STATUS_BADGE[selected.status] || 'bg-secondary'} mb-1`}>
                        {selected.status}
                      </span>
                      <div className="small text-muted">
                        Pending Turn: <strong>{selected.pendingActorRole}</strong>
                      </div>
                    </div>
                  </div>

                  <div className="row g-2 mb-3 small">
                    <div className="col-sm-4">
                      <div className="p-2 rounded bg-light border">
                        <div className="text-muted">Latest Offer Qty</div>
                        <div className="fw-bold fs-6">{selected.requestedQty} {selected.listingUnit}</div>
                      </div>
                    </div>
                    <div className="col-sm-4">
                      <div className="p-2 rounded bg-light border">
                        <div className="text-muted">Listing Available</div>
                        <div className="fw-bold fs-6 text-success">
                          {selected.listingAvailableQty} {selected.listingUnit}
                        </div>
                      </div>
                    </div>
                    <div className="col-sm-4">
                      <div className="p-2 rounded bg-light border">
                        <div className="text-muted">Exchange Record</div>
                        <div className="fw-bold fs-6">
                          {selected.exchangeId ? (
                            <Link to="/exchanges" className="text-decoration-none">
                              #{selected.exchangeId} ({selected.exchangeStatus})
                            </Link>
                          ) : (
                            'Not Reserved Yet'
                          )}
                        </div>
                      </div>
                    </div>
                  </div>

                  {selected.proposedTerms && (
                    <div className="p-2 rounded bg-light border small mb-3">
                      <span className="text-muted fw-semibold">Current Terms: </span>
                      {selected.proposedTerms}
                    </div>
                  )}

                  {actionMsg && <div className="alert alert-success py-2 small">{actionMsg}</div>}
                  {actionError && <div className="alert alert-danger py-2 small">{actionError}</div>}

                  {(isUsersTurn || canBuyerCancel) && (
                    <div className="border rounded p-3 mb-4 bg-body-tertiary">
                      <h6 className="fw-bold mb-2">Negotiation Actions</h6>

                      {isUsersTurn && (
                        <>
                          <div className="mb-2">
                            <input
                              type="text"
                              className="form-control form-control-sm"
                              placeholder="Optional decision note (included in audit history)"
                              value={decisionNote}
                              onChange={(e) => setDecisionNote(e.target.value)}
                            />
                          </div>
                          <div className="d-flex flex-wrap gap-2 mb-2">
                            <button
                              type="button"
                              className="btn btn-success btn-sm"
                              disabled={submitting}
                              onClick={() => handleDecision('ACCEPT')}
                            >
                              <i className="bi bi-check2-circle me-1"></i>
                              Accept &amp; Reserve ({selected.requestedQty} {selected.listingUnit})
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline-primary btn-sm"
                              disabled={submitting}
                              onClick={() => {
                                setShowCounterForm((prev) => !prev);
                                setCounterQty(String(selected.requestedQty));
                                setCounterTerms(selected.proposedTerms || '');
                              }}
                            >
                              <i className="bi bi-arrow-left-right me-1"></i>
                              Counter-Offer
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline-danger btn-sm"
                              disabled={submitting}
                              onClick={() => handleDecision('REJECT')}
                            >
                              Reject
                            </button>
                          </div>
                        </>
                      )}

                      {canBuyerCancel && (
                        <button
                          type="button"
                          className="btn btn-outline-secondary btn-sm"
                          disabled={submitting}
                          onClick={() => handleDecision('CANCEL')}
                        >
                          Cancel Request
                        </button>
                      )}

                      {showCounterForm && isUsersTurn && (
                        <div className="mt-3 pt-3 border-top">
                          <div className="row g-2">
                            <div className="col-sm-4">
                              <label className="form-label small fw-semibold mb-1">
                                Revised Qty ({selected.listingUnit}) *
                              </label>
                              <input
                                type="number"
                                step="0.001"
                                min="0.001"
                                className="form-control form-control-sm"
                                value={counterQty}
                                onChange={(e) => setCounterQty(e.target.value)}
                              />
                            </div>
                            <div className="col-sm-8">
                              <label className="form-label small fw-semibold mb-1">Revised Terms</label>
                              <input
                                type="text"
                                className="form-control form-control-sm"
                                value={counterTerms}
                                onChange={(e) => setCounterTerms(e.target.value)}
                                placeholder="Updated pickup schedule or lot split terms"
                              />
                            </div>
                            <div className="col-12">
                              <label className="form-label small fw-semibold mb-1">Counter-Offer Note</label>
                              <input
                                type="text"
                                className="form-control form-control-sm"
                                value={counterNote}
                                onChange={(e) => setCounterNote(e.target.value)}
                                placeholder="Reason for quantity/terms adjustment"
                              />
                            </div>
                            <div className="col-12">
                              <button
                                type="button"
                                className="btn btn-primary btn-sm"
                                disabled={submitting}
                                onClick={() => handleDecision('COUNTER')}
                              >
                                Send Counter-Offer
                              </button>
                            </div>
                          </div>
                        </div>
                      )}
                    </div>
                  )}

                  <h6 className="fw-bold mb-2">
                    <i className="bi bi-clock-history me-1"></i>
                    Full Counter-Offer History ({selected.history?.length || 0} events)
                  </h6>
                  <div className="list-group list-group-flush border rounded">
                    {(selected.history || []).map((entry, idx) => {
                      const sideLabel =
                        entry.actorRole === 'VERIFIER'
                          ? 'VERIFIER'
                          : entry.actorUserId === selected.supplierUserId
                            ? 'Supplier'
                            : 'Buyer';
                      return (
                        <div className="list-group-item small" key={entry.id}>
                          <div className="d-flex justify-content-between align-items-center mb-1">
                            <div>
                              <span className="text-muted me-2">#{idx + 1}</span>
                              <span className={`badge ${ACTION_BADGE[entry.action] || 'bg-secondary'} me-2`}>
                                {entry.action}
                              </span>
                              <strong>{entry.actorName}</strong>{' '}
                              <span className="text-muted">({sideLabel})</span>
                            </div>
                            <span className="text-muted" style={{ fontSize: '0.78rem' }}>
                              {formatDateTime(entry.createdAt)}
                            </span>
                          </div>
                          <div>
                            Proposed Qty: <strong>{entry.proposedQty} {selected.listingUnit}</strong>
                            {entry.note && <span className="text-muted"> — {entry.note}</span>}
                          </div>
                          {entry.proposedTerms && (
                            <div className="text-secondary mt-1">Terms: {entry.proposedTerms}</div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}

export default NegotiationsPage;
