import React, { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import {
  formatCategory,
  formatCondition,
  formatDateTime,
  getConditionBadge,
  resolveImageUrl,
} from '../constants/materials';

function ListingDetailPage() {
  const { id } = useParams();
  const { user, businessProfile } = useAuth();
  const location = useLocation();

  const [listing, setListing] = useState(null);
  const [activeImage, setActiveImage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [flash, setFlash] = useState(location.state?.flash || '');
  const [reqQty, setReqQty] = useState('');
  const [proposedTerms, setProposedTerms] = useState('');
  const [reqError, setReqError] = useState('');
  const [reqSuccess, setReqSuccess] = useState(null);
  const [reqSubmitting, setReqSubmitting] = useState(false);

  const [showFlagForm, setShowFlagForm] = useState(false);
  const [flagReason, setFlagReason] = useState('Miscategorized material');
  const [flagDetails, setFlagDetails] = useState('');
  const [flagError, setFlagError] = useState('');
  const [flagSuccess, setFlagSuccess] = useState('');
  const [flagSubmitting, setFlagSubmitting] = useState(false);

  const loadListing = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await api.get(`/material-listings/${id}`);
      setListing(data);
      setActiveImage(0);
    } catch (err) {
      setError(err.response?.data?.message || 'Material listing not found.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadListing();
  }, [loadListing]);

  const handleToggleStatus = async () => {
    if (!listing) return;
    const nextStatus = listing.status === 'ACTIVE' ? 'PAUSED' : 'ACTIVE';
    try {
      const { data } = await api.patch(`/material-listings/${listing.id}/status`, { status: nextStatus });
      setListing(data);
      setFlash(`Listing status updated to ${data.status}.`);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update listing status.');
    }
  };

  const handleRequestSubmit = async (e) => {
    e.preventDefault();
    setReqError('');
    setReqSuccess(null);
    const parsedQty = Number(reqQty);
    if (!parsedQty || parsedQty <= 0) {
      setReqError('Requested quantity must be positive.');
      return;
    }
    setReqSubmitting(true);
    try {
      const { data } = await api.post(`/material-listings/${listing.id}/requests`, {
        requestedQty: parsedQty,
        proposedTerms: proposedTerms.trim() || null,
      });
      setReqSuccess(data);
      setReqQty('');
      setProposedTerms('');
    } catch (err) {
      const data = err.response?.data;
      setReqError(data?.fieldErrors?.requestedQty || data?.message || 'Unable to submit exchange request.');
    } finally {
      setReqSubmitting(false);
    }
  };

  const handleFlagSubmit = async (e) => {
    e.preventDefault();
    setFlagError('');
    setFlagSuccess('');
    if (!flagReason.trim()) {
      setFlagError('Please select or enter a reason.');
      return;
    }
    setFlagSubmitting(true);
    try {
      await api.post(`/material-listings/${listing.id}/flags`, {
        reason: flagReason.trim(),
        details: flagDetails.trim() || null,
      });
      setFlagSuccess('Listing flagged for Reviewer moderation review.');
      setFlagDetails('');
      setShowFlagForm(false);
    } catch (err) {
      setFlagError(err.response?.data?.message || 'Unable to flag listing.');
    } finally {
      setFlagSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-success" role="status"></div>
      </div>
    );
  }

  if (error || !listing) {
    return (
      <div className="container py-5">
        <div className="alert alert-danger">{error || 'Listing not found.'}</div>
        <Link to="/marketplace" className="btn btn-outline-secondary btn-sm">Back to Marketplace</Link>
      </div>
    );
  }

  const isOwnerOrg = user?.role === 'ORGANIZATION'
    && (businessProfile?.id ? businessProfile.id === listing.supplierId : user?.id === listing.supplierUserId);
  const canRequestListing = user?.role === 'ORGANIZATION' && !isOwnerOrg;
  const images = listing.images || [];
  const mainImage = images[activeImage]?.fileUrl;

  return (
    <div className="container py-4">
      <div className="mb-3">
        <Link to="/marketplace" className="text-decoration-none small">
          <i className="bi bi-arrow-left me-1"></i> Back to Marketplace
        </Link>
      </div>

      {flash && (
        <div className="alert alert-success alert-dismissible fade show py-2 small" role="alert">
          {flash}
          <button type="button" className="btn-close" onClick={() => setFlash('')}></button>
        </div>
      )}

      <div className="row g-4">
        <div className="col-lg-7">
          <div className="card border-0 shadow-sm mb-3 overflow-hidden">
            {mainImage ? (
              <img
                src={resolveImageUrl(mainImage)}
                alt={listing.title}
                className="w-100 bg-light"
                style={{ maxHeight: '380px', objectFit: 'cover' }}
              />
            ) : (
              <div className="bg-light d-flex flex-column align-items-center justify-content-center text-muted" style={{ height: '300px' }}>
                <i className="bi bi-image fs-1"></i>
                <small>No photos uploaded</small>
              </div>
            )}
            {images.length > 1 && (
              <div className="card-footer bg-white d-flex gap-2 overflow-auto">
                {images.map((img, idx) => (
                  <button
                    key={img.id}
                    type="button"
                    className={`btn p-0 border ${idx === activeImage ? 'border-success border-2' : ''}`}
                    onClick={() => setActiveImage(idx)}
                  >
                    <img
                      src={resolveImageUrl(img.fileUrl)}
                      alt={img.originalFilename || `Photo ${idx + 1}`}
                      style={{ width: '72px', height: '54px', objectFit: 'cover' }}
                    />
                  </button>
                ))}
              </div>
            )}
          </div>

          <div className="card border-0 shadow-sm">
            <div className="card-body">
              <div className="d-flex flex-wrap gap-2 mb-2">
                <span className="badge bg-success-subtle text-success border border-success-subtle">
                  {formatCategory(listing.category)}
                </span>
                <span className={`badge ${getConditionBadge(listing.conditionGrade)}`}>
                  {formatCondition(listing.conditionGrade)}
                </span>
                <span className="badge bg-dark">{listing.status}</span>
              </div>

              <h3 className="fw-bold mb-2">{listing.title}</h3>
              <p className="text-secondary">{listing.description}</p>

              <hr />
              <div className="row g-3 small">
                <div className="col-sm-6">
                  <div className="text-muted">Material Composition</div>
                  <div className="fw-semibold">{listing.composition}</div>
                </div>
                <div className="col-sm-6">
                  <div className="text-muted">Dimensions / Format</div>
                  <div className="fw-semibold">{listing.dimensions || 'Not specified'}</div>
                </div>
                <div className="col-sm-6">
                  <div className="text-muted">Pickup Location</div>
                  <div className="fw-semibold">
                    {listing.location} {listing.areaCode ? `(${listing.areaCode})` : ''}
                    {listing.distanceKm !== null && listing.distanceKm !== undefined && (
                      <span className="ms-2 badge bg-light text-dark border">~{listing.distanceKm} km away</span>
                    )}
                  </div>
                </div>
                <div className="col-sm-6">
                  <div className="text-muted">Pickup Window</div>
                  <div className="fw-semibold">
                    {formatDateTime(listing.pickupWindowStart)} — {formatDateTime(listing.pickupWindowEnd)}
                  </div>
                </div>
                <div className="col-12">
                  <div className="text-muted">Pickup Terms & Handling</div>
                  <div className="fw-semibold">{listing.pickupTerms}</div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="col-lg-5">
          <div className="card border-0 shadow-sm mb-3">
            <div className="card-body">
              <h5 className="fw-bold mb-3">Quantity Availability</h5>
              <div className="row text-center g-2 mb-3">
                <div className="col-4">
                  <div className="p-2 bg-success-subtle rounded">
                    <div className="small text-muted">Available</div>
                    <div className="fw-bold text-success fs-5">{listing.availableQuantity}</div>
                    <div style={{ fontSize: '0.75rem' }}>{listing.unit}</div>
                  </div>
                </div>
                <div className="col-4">
                  <div className="p-2 bg-warning-subtle rounded">
                    <div className="small text-muted">Reserved</div>
                    <div className="fw-bold text-dark fs-5">{listing.reservedQuantity}</div>
                    <div style={{ fontSize: '0.75rem' }}>{listing.unit}</div>
                  </div>
                </div>
                <div className="col-4">
                  <div className="p-2 bg-light rounded">
                    <div className="small text-muted">Total Listed</div>
                    <div className="fw-bold fs-5">{listing.quantity}</div>
                    <div style={{ fontSize: '0.75rem' }}>{listing.unit}</div>
                  </div>
                </div>
              </div>

              <div className="border rounded p-3 bg-light small">
                <div className="text-muted">Supplier Organization</div>
                <div className="fw-bold fs-6">
                  {listing.supplierOrganizationName}{' '}
                  {listing.supplierVerificationStatus === 'VERIFIED' && (
                    <span className="badge bg-success ms-1">Verified</span>
                  )}
                </div>
                <div className="text-secondary">{listing.supplierBusinessType}</div>
              </div>

              {isOwnerOrg && (
                <div className="mt-3">
                  <div className="small text-muted mb-2">
                    <i className="bi bi-building-check me-1 text-success"></i>
                    Owned by your organization (you act as <strong>Supplier</strong> on this listing).
                  </div>
                  <div className="d-flex flex-wrap gap-2">
                    {listing.editable ? (
                      <>
                        <Link to={`/listings/${listing.id}/edit`} className="btn btn-primary btn-sm flex-grow-1">
                          <i className="bi bi-pencil-square me-1"></i> Edit Listing
                        </Link>
                        <button
                          type="button"
                          className="btn btn-outline-secondary btn-sm"
                          onClick={handleToggleStatus}
                        >
                          {listing.status === 'ACTIVE' ? 'Pause Listing' : 'Reactivate'}
                        </button>
                      </>
                    ) : (
                      <div className="alert alert-warning py-2 small mb-0 w-100">
                        <i className="bi bi-lock-fill me-1"></i>
                        Editing locked: quantity has been reserved/committed or listing is {listing.status}.
                      </div>
                    )}
                  </div>
                </div>
              )}
            </div>
          </div>

          {canRequestListing && (
            <div className="card border-0 shadow-sm mb-3">
              <div className="card-body">
                <h5 className="fw-bold mb-2">Request Material Quantity</h5>
                {listing.status !== 'ACTIVE' || Number(listing.availableQuantity) <= 0 ? (
                  <div className="alert alert-secondary py-2 small mb-0">
                    This listing is currently <strong>{listing.status}</strong> and unavailable for new requests.
                  </div>
                ) : (
                  <>
                    <p className="small text-muted mb-3">
                      Available to request: up to <strong>{listing.availableQuantity} {listing.unit}</strong>.
                    </p>
                    {reqError && (
                      <div className="alert alert-danger py-2 small" role="alert">
                        <i className="bi bi-exclamation-circle-fill me-1"></i>
                        {reqError}
                      </div>
                    )}
                    {reqSuccess && (
                      <div className="alert alert-success py-2 small" role="alert">
                        Request #{reqSuccess.id} submitted for <strong>{reqSuccess.requestedQty} {listing.unit}</strong>.{' '}
                        <Link to="/requests" className="alert-link">Track in Negotiations →</Link>
                      </div>
                    )}
                    <form onSubmit={handleRequestSubmit}>
                      <div className="mb-2">
                        <label htmlFor="reqQtyInput" className="form-label small fw-semibold">
                          Requested Quantity ({listing.unit}) *
                        </label>
                        <input
                          id="reqQtyInput"
                          type="number"
                          step="0.001"
                          min="0.001"
                          className="form-control form-control-sm"
                          value={reqQty}
                          onChange={(e) => setReqQty(e.target.value)}
                          placeholder={`Max ${listing.availableQuantity}`}
                          required
                        />
                      </div>
                      <div className="mb-3">
                        <label htmlFor="reqTermsInput" className="form-label small fw-semibold">
                          Proposed Collection Terms / Quote Note
                        </label>
                        <textarea
                          id="reqTermsInput"
                          rows={2}
                          className="form-control form-control-sm"
                          value={proposedTerms}
                          onChange={(e) => setProposedTerms(e.target.value)}
                          placeholder="Preferred pickup date/vehicle or reuse terms..."
                        ></textarea>
                      </div>
                      <button
                        type="submit"
                        className="btn btn-success btn-sm w-100 fw-semibold"
                        disabled={reqSubmitting}
                      >
                        {reqSubmitting ? 'Submitting Request...' : 'Submit Material Request'}
                      </button>
                    </form>
                  </>
                )}
              </div>
            </div>
          )}

          {/* Flag Questionable Listing */}
          <div className="card border-0 shadow-sm">
            <div className="card-body">
              <div className="d-flex justify-content-between align-items-center">
                <span className="small fw-semibold text-muted">Trust & Safety</span>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-sm"
                  onClick={() => {
                    setShowFlagForm((prev) => !prev);
                    setFlagError('');
                  }}
                >
                  <i className="bi bi-flag me-1"></i>
                  Flag Listing
                </button>
              </div>
              {flagSuccess && (
                <div className="alert alert-success py-2 small mt-2 mb-0">{flagSuccess}</div>
              )}
              {flagError && (
                <div className="alert alert-danger py-2 small mt-2 mb-0">{flagError}</div>
              )}
              {showFlagForm && (
                <form onSubmit={handleFlagSubmit} className="mt-3 pt-2 border-top">
                  <div className="mb-2">
                    <label className="form-label small fw-semibold mb-1">Reason *</label>
                    <select
                      className="form-select form-select-sm"
                      value={flagReason}
                      onChange={(e) => setFlagReason(e.target.value)}
                    >
                      <option value="Miscategorized material">Miscategorized material</option>
                      <option value="Suspected hazardous or restricted content">
                        Suspected hazardous or restricted content
                      </option>
                      <option value="Condition verification requested">Condition verification requested</option>
                      <option value="Inaccurate quantity or misleading photo">
                        Inaccurate quantity or misleading photo
                      </option>
                    </select>
                  </div>
                  <div className="mb-2">
                    <label className="form-label small fw-semibold mb-1">Additional Details</label>
                    <textarea
                      rows={2}
                      className="form-control form-control-sm"
                      value={flagDetails}
                      onChange={(e) => setFlagDetails(e.target.value)}
                      placeholder="Describe the concern for the reviewer..."
                    ></textarea>
                  </div>
                  <button
                    type="submit"
                    className="btn btn-danger btn-sm w-100"
                    disabled={flagSubmitting}
                  >
                    {flagSubmitting ? 'Submitting Flag...' : 'Submit Flag to Reviewer'}
                  </button>
                </form>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default ListingDetailPage;
