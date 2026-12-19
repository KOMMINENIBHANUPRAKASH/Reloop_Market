import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import { formatDateTime, resolveImageUrl } from '../constants/materials';

const EXCHANGE_BADGE = {
  RESERVED: 'bg-warning text-dark',
  SCHEDULED: 'bg-info text-dark',
  IN_HANDOVER: 'bg-primary',
  DISPUTED: 'bg-danger',
  VERIFIED: 'bg-success',
  CANCELLED: 'bg-secondary',
};

function toDateTimeInput(dt) {
  if (!dt) return '';
  return dt.length >= 16 ? dt.slice(0, 16) : dt;
}

function ExchangesPage() {
  const { user } = useAuth();

  const [exchanges, setExchanges] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionMsg, setActionMsg] = useState('');
  const [actionError, setActionError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [pickupSlot, setPickupSlot] = useState('');
  const [pickupNotes, setPickupNotes] = useState('');
  const [confirmedQty, setConfirmedQty] = useState('');
  const [handoverNotes, setHandoverNotes] = useState('');
  const [proofFile, setProofFile] = useState(null);

  const loadExchanges = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await api.get('/exchanges');
      setExchanges(data);
      setSelectedId((prev) => {
        if (prev && data.some((x) => x.id === prev)) return prev;
        return data[0]?.id || null;
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load exchanges.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadExchanges();
  }, [loadExchanges]);

  const filteredExchanges = exchanges.filter((ex) =>
    statusFilter === 'ALL' ? true : ex.status === statusFilter
  );

  const selected = exchanges.find((x) => x.id === selectedId) || filteredExchanges[0] || null;

  useEffect(() => {
    if (selected) {
      setPickupSlot(toDateTimeInput(selected.pickupSlot) || toDateTimeInput(selected.listingPickupWindowStart));
      setPickupNotes(selected.pickupNotes || '');
      setConfirmedQty(String(selected.agreedQty ?? ''));
      setHandoverNotes('');
      setProofFile(null);
    }
  }, [selected?.id]); // eslint-disable-line react-hooks/exhaustive-deps

  const scheduledUpcoming = exchanges
    .filter((ex) => ex.pickupSlot)
    .slice()
    .sort((a, b) => new Date(a.pickupSlot) - new Date(b.pickupSlot));

  const handleSchedule = async (e) => {
    e.preventDefault();
    if (!selected) return;
    setActionMsg('');
    setActionError('');
    if (!pickupSlot) {
      setActionError('Please choose a pickup date and time.');
      return;
    }
    setSubmitting(true);
    try {
      const formatted = pickupSlot.length === 16 ? `${pickupSlot}:00` : pickupSlot;
      const { data } = await api.post(`/exchanges/${selected.id}/schedule`, {
        pickupSlot: formatted,
        pickupNotes: pickupNotes.trim() || null,
      });
      setExchanges((prev) => prev.map((x) => (x.id === data.id ? data : x)));
      setActionMsg(data.message || 'Collection slot scheduled.');
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to schedule pickup slot.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmHandover = async (e) => {
    e.preventDefault();
    if (!selected) return;
    setActionMsg('');
    setActionError('');
    const parsedQty = Number(confirmedQty);
    if (Number.isNaN(parsedQty) || parsedQty < 0) {
      setActionError('Confirmed quantity must be 0 or greater.');
      return;
    }

    setSubmitting(true);
    try {
      let latestExchange = selected;
      if (proofFile) {
        const fd = new FormData();
        fd.append('file', proofFile);
        const proofRes = await api.post(`/exchanges/${selected.id}/handover/proof`, fd);
        latestExchange = proofRes.data;
        setProofFile(null);
      }

      const { data } = await api.post(`/exchanges/${selected.id}/handover`, {
        confirmedQty: parsedQty,
        notes: handoverNotes.trim() || null,
        proofUrl: latestExchange.handoverProof?.proofUrl || null,
      });
      setExchanges((prev) => prev.map((x) => (x.id === data.id ? data : x)));
      setHandoverNotes('');
      setActionMsg(data.message || 'Handover confirmation recorded.');
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to confirm handover.');
    } finally {
      setSubmitting(false);
    }
  };

  const hp = selected?.handoverProof;
  const isSupplier = selected ? selected.supplierUserId === user?.id : false;
  const actingSideLabel = isSupplier ? 'Supplier' : 'Buyer';
  const userAlreadyConfirmed = selected
    ? (isSupplier ? Boolean(hp?.supplierConfirmedAt) : Boolean(hp?.buyerConfirmedAt))
    : false;
  const canSchedule = selected && (selected.status === 'RESERVED' || selected.status === 'SCHEDULED');
  const canConfirmHandover =
    selected &&
    (selected.status === 'SCHEDULED' || selected.status === 'IN_HANDOVER') &&
    !userAlreadyConfirmed;

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <h2 className="fw-bold mb-1">Exchange Calendar & Handover Confirmation</h2>
          <p className="text-muted small mb-0">
            Schedule collection slots within listing pickup windows and confirm two-party handover quantities.
          </p>
        </div>
        <Link to="/requests" className="btn btn-outline-success btn-sm">
          View Negotiations
        </Link>
      </div>

      {/* Scheduled Collection Calendar Strip */}
      {scheduledUpcoming.length > 0 && (
        <div className="card border-0 shadow-sm mb-4">
          <div className="card-header bg-white fw-bold small">
            <i className="bi bi-calendar3 me-2 text-success"></i>
            Collection Calendar ({scheduledUpcoming.length} scheduled)
          </div>
          <div className="card-body py-2">
            <div className="d-flex gap-2 overflow-auto pb-1">
              {scheduledUpcoming.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setSelectedId(item.id)}
                  className={`btn text-start border flex-shrink-0 ${selected?.id === item.id ? 'border-success bg-success-subtle' : 'bg-light'}`}
                  style={{ minWidth: '220px' }}
                >
                  <div className="d-flex justify-content-between align-items-center mb-1">
                    <span className="fw-bold small">Exchange #{item.id}</span>
                    <span className={`badge ${EXCHANGE_BADGE[item.status]}`}>{item.status}</span>
                  </div>
                  <div className="small fw-semibold text-truncate" style={{ maxWidth: '200px' }}>
                    {item.listingTitle}
                  </div>
                  <div className="text-muted" style={{ fontSize: '0.76rem' }}>
                    <i className="bi bi-clock me-1"></i>
                    {formatDateTime(item.pickupSlot)}
                  </div>
                </button>
              ))}
            </div>
          </div>
        </div>
      )}

      <ul className="nav nav-pills mb-3 gap-1">
        {['ALL', 'RESERVED', 'SCHEDULED', 'IN_HANDOVER', 'DISPUTED', 'VERIFIED'].map((st) => (
          <li className="nav-item" key={st}>
            <button
              type="button"
              className={`nav-link btn-sm ${statusFilter === st ? 'active bg-success' : 'text-dark bg-white border'}`}
              onClick={() => setStatusFilter(st)}
            >
              {st} ({st === 'ALL' ? exchanges.length : exchanges.filter((x) => x.status === st).length})
            </button>
          </li>
        ))}
      </ul>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-success" role="status"></div>
        </div>
      ) : filteredExchanges.length === 0 ? (
        <div className="card border-0 shadow-sm text-center py-5">
          <div className="card-body">
            <i className="bi bi-truck fs-1 text-muted d-block mb-2"></i>
            <h5 className="fw-bold">No exchanges in this state</h5>
            <p className="text-muted small mb-0">
              Accepted requests automatically create reserved exchanges ready for scheduling.
            </p>
          </div>
        </div>
      ) : (
        <div className="row g-3">
          <div className="col-lg-4">
            <div className="list-group shadow-sm">
              {filteredExchanges.map((ex) => (
                <button
                  key={ex.id}
                  type="button"
                  className={`list-group-item list-group-item-action text-start ${selected?.id === ex.id ? 'border-success bg-success-subtle text-dark' : ''}`}
                  onClick={() => {
                    setSelectedId(ex.id);
                    setActionMsg('');
                    setActionError('');
                  }}
                >
                  <div className="d-flex justify-content-between align-items-center">
                    <span className="fw-bold small">Exchange #{ex.id}</span>
                    <span className={`badge ${EXCHANGE_BADGE[ex.status]}`}>{ex.status}</span>
                  </div>
                  <div className="small fw-semibold mt-1">{ex.listingTitle}</div>
                  <div className="small text-muted">
                    Role: <strong>{ex.supplierUserId === user?.id ? 'Supplier' : 'Buyer'}</strong> • Agreed:{' '}
                    <strong>{ex.agreedQty} {ex.listingUnit}</strong>
                  </div>
                  <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                    {ex.pickupSlot ? `Slot: ${formatDateTime(ex.pickupSlot)}` : 'Unscheduled — pick a slot'}
                  </div>
                </button>
              ))}
            </div>
          </div>

          <div className="col-lg-8">
            {selected && (
              <div className="card border-0 shadow-sm">
                <div className="card-body">
                  <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
                    <div>
                      <div className="small text-muted">
                        Exchange #{selected.id} • Request #{selected.requestId}
                      </div>
                      <h4 className="fw-bold mb-1">
                        <Link to={`/listings/${selected.listingId}`} className="text-decoration-none">
                          {selected.listingTitle}
                        </Link>
                      </h4>
                      <div className="small text-secondary">
                        Supplier: <strong>{selected.supplierOrganizationName}</strong> → Buyer:{' '}
                        <strong>{selected.buyerOrganizationName}</strong>
                      </div>
                    </div>
                    <span className={`badge fs-6 ${EXCHANGE_BADGE[selected.status]}`}>
                      {selected.status}
                    </span>
                  </div>

                  <div className="row g-2 small mb-3">
                    <div className="col-sm-4">
                      <div className="p-2 bg-light border rounded">
                        <div className="text-muted">Agreed Quantity</div>
                        <div className="fw-bold fs-6">{selected.agreedQty} {selected.listingUnit}</div>
                      </div>
                    </div>
                    <div className="col-sm-4">
                      <div className="p-2 bg-light border rounded">
                        <div className="text-muted">Pickup Location</div>
                        <div className="fw-semibold">{selected.listingLocation}</div>
                      </div>
                    </div>
                    <div className="col-sm-4">
                      <div className="p-2 bg-light border rounded">
                        <div className="text-muted">Scheduled Slot</div>
                        <div className="fw-semibold">
                          {selected.pickupSlot ? formatDateTime(selected.pickupSlot) : 'Not Scheduled'}
                        </div>
                      </div>
                    </div>
                  </div>

                  {actionMsg && <div className="alert alert-success py-2 small">{actionMsg}</div>}
                  {actionError && <div className="alert alert-danger py-2 small">{actionError}</div>}

                  {selected.status === 'DISPUTED' && (
                    <div className="alert alert-danger" role="alert">
                      <h6 className="alert-heading fw-bold mb-1">
                        <i className="bi bi-exclamation-triangle-fill me-2"></i>
                        Quantity Discrepancy Escalated to Reviewer
                      </h6>
                      <p className="small mb-0">
                        Supplier confirmed <strong>{hp?.supplierQty} {selected.listingUnit}</strong> while Buyer confirmed{' '}
                        <strong>{hp?.buyerQty} {selected.listingUnit}</strong>. A reviewer will inspect the proof and finalize the verified quantity.
                      </p>
                    </div>
                  )}

                  {selected.status === 'VERIFIED' && (
                    <div className="alert alert-success" role="alert">
                      <h6 className="alert-heading fw-bold mb-1">
                        <i className="bi bi-patch-check-fill me-2"></i>
                        Handover Verified ({hp?.verifiedQty} {selected.listingUnit})
                      </h6>
                      <p className="small mb-0">
                        Confirmed at {formatDateTime(hp?.confirmedAt)}. {hp?.resolutionNotes}
                        {hp?.verifierName ? ` Reviewed by: ${hp.verifierName}.` : ''}
                      </p>
                    </div>
                  )}

                  {/* Step 1: Collection Slot Scheduling */}
                  <div className="border rounded p-3 mb-3 bg-body-tertiary">
                    <h6 className="fw-bold mb-1">1. Collection Slot Scheduling</h6>
                    <p className="text-muted small mb-2">
                      Allowed listing window: {formatDateTime(selected.listingPickupWindowStart)} to{' '}
                      {formatDateTime(selected.listingPickupWindowEnd)}
                    </p>
                    {canSchedule ? (
                      <form onSubmit={handleSchedule}>
                        <div className="row g-2 align-items-end">
                          <div className="col-sm-5">
                            <label className="form-label small fw-semibold mb-1">Pickup Date & Time *</label>
                            <input
                              type="datetime-local"
                              className="form-control form-control-sm"
                              value={pickupSlot}
                              onChange={(e) => setPickupSlot(e.target.value)}
                              required
                            />
                          </div>
                          <div className="col-sm-5">
                            <label className="form-label small fw-semibold mb-1">Logistics / Dock Notes</label>
                            <input
                              type="text"
                              className="form-control form-control-sm"
                              value={pickupNotes}
                              onChange={(e) => setPickupNotes(e.target.value)}
                              placeholder="Gate, vehicle plate, contact..."
                            />
                          </div>
                          <div className="col-sm-2">
                            <button type="submit" className="btn btn-primary btn-sm w-100" disabled={submitting}>
                              {selected.pickupSlot ? 'Update' : 'Schedule'}
                            </button>
                          </div>
                        </div>
                      </form>
                    ) : (
                      <div className="small text-secondary">
                        Slot locked at <strong>{formatDateTime(selected.pickupSlot)}</strong>
                        {selected.pickupNotes ? ` — ${selected.pickupNotes}` : ''}
                      </div>
                    )}
                  </div>

                  {/* Step 2: Two-Party Handover Confirmation */}
                  <div className="border rounded p-3">
                    <h6 className="fw-bold mb-3">2. Two-Party Handover Confirmation</h6>
                    <div className="row g-2 mb-3 small">
                      <div className="col-md-6">
                        <div className={`p-2 border rounded h-100 ${hp?.supplierConfirmedAt ? 'bg-success-subtle border-success' : 'bg-light'}`}>
                          <div className="fw-bold">Supplier Confirmation</div>
                          {hp?.supplierConfirmedAt ? (
                            <>
                              <div>Quantity: <strong>{hp.supplierQty} {selected.listingUnit}</strong></div>
                              <div className="text-muted">At: {formatDateTime(hp.supplierConfirmedAt)}</div>
                              {hp.supplierNotes && <div className="text-secondary">Note: {hp.supplierNotes}</div>}
                            </>
                          ) : (
                            <div className="text-muted">Awaiting supplier confirmation</div>
                          )}
                        </div>
                      </div>
                      <div className="col-md-6">
                        <div className={`p-2 border rounded h-100 ${hp?.buyerConfirmedAt ? 'bg-success-subtle border-success' : 'bg-light'}`}>
                          <div className="fw-bold">Buyer Confirmation</div>
                          {hp?.buyerConfirmedAt ? (
                            <>
                              <div>Quantity: <strong>{hp.buyerQty} {selected.listingUnit}</strong></div>
                              <div className="text-muted">At: {formatDateTime(hp.buyerConfirmedAt)}</div>
                              {hp.buyerNotes && <div className="text-secondary">Note: {hp.buyerNotes}</div>}
                            </>
                          ) : (
                            <div className="text-muted">Awaiting buyer confirmation</div>
                          )}
                        </div>
                      </div>
                    </div>

                    {hp?.proofUrl && (
                      <div className="mb-3">
                        <div className="small fw-semibold text-muted mb-1">Uploaded Handover Proof Photo</div>
                        <img
                          src={resolveImageUrl(hp.proofUrl)}
                          alt="Handover Proof"
                          className="rounded border"
                          style={{ maxHeight: '160px', objectFit: 'cover' }}
                        />
                      </div>
                    )}

                    {selected.status === 'RESERVED' && (
                      <div className="alert alert-warning py-2 small mb-0">
                        Schedule a collection slot above before confirming handover.
                      </div>
                    )}

                    {userAlreadyConfirmed && (selected.status === 'IN_HANDOVER' || selected.status === 'DISPUTED') && (
                      <div className="alert alert-info py-2 small mb-0">
                        Your party has submitted confirmation. Waiting on counterpart / reviewer resolution.
                      </div>
                    )}

                    {canConfirmHandover && (
                      <form onSubmit={handleConfirmHandover} className="pt-2 border-top">
                        <div className="row g-2">
                          <div className="col-sm-4">
                            <label className="form-label small fw-semibold mb-1">
                              Actual Handover Qty ({selected.listingUnit}) *
                            </label>
                            <input
                              type="number"
                              step="0.001"
                              min="0"
                              className="form-control form-control-sm"
                              value={confirmedQty}
                              onChange={(e) => setConfirmedQty(e.target.value)}
                              required
                            />
                          </div>
                          <div className="col-sm-8">
                            <label className="form-label small fw-semibold mb-1">Handover Condition / Scale Notes</label>
                            <input
                              type="text"
                              className="form-control form-control-sm"
                              value={handoverNotes}
                              onChange={(e) => setHandoverNotes(e.target.value)}
                              placeholder="Record measured weight/count or variance details..."
                            />
                          </div>
                          <div className="col-12">
                            <label className="form-label small fw-semibold mb-1">Optional Handover Proof Photo</label>
                            <input
                              type="file"
                              accept="image/jpeg,image/png,image/webp"
                              className="form-control form-control-sm"
                              onChange={(e) => setProofFile(e.target.files?.[0] || null)}
                            />
                          </div>
                          <div className="col-12">
                            <button type="submit" className="btn btn-success btn-sm" disabled={submitting}>
                              <i className="bi bi-check2-all me-1"></i>
                              Submit {actingSideLabel} Handover Confirmation
                            </button>
                          </div>
                        </div>
                      </form>
                    )}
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

export default ExchangesPage;
