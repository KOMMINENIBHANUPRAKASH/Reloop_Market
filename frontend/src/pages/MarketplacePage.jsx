import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import {
  CONDITION_GRADES,
  MATERIAL_CATEGORIES,
  formatCategory,
  formatCondition,
  formatDateTime,
  getConditionBadge,
  resolveImageUrl,
} from '../constants/materials';

const INITIAL_FILTERS = {
  q: '',
  category: '',
  condition: '',
  minQty: '',
  maxQty: '',
  areaCode: '',
  maxDistanceKm: '',
  pickupFrom: '',
  pickupTo: '',
  sort: 'newest',
  mineOnly: false,
};

function MarketplacePage() {
  const { user, businessProfile } = useAuth();
  const [filters, setFilters] = useState(INITIAL_FILTERS);
  const [pageData, setPageData] = useState({
    content: [],
    page: 0,
    size: 9,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchListings = useCallback(async (activeFilters, pageNumber = 0) => {
    setLoading(true);
    setError('');
    try {
      const params = {
        page: pageNumber,
        size: 9,
        sort: activeFilters.sort || 'newest',
      };
      if (activeFilters.q.trim()) params.q = activeFilters.q.trim();
      if (activeFilters.category) params.category = activeFilters.category;
      if (activeFilters.condition) params.condition = activeFilters.condition;
      if (activeFilters.minQty) params.minQty = activeFilters.minQty;
      if (activeFilters.maxQty) params.maxQty = activeFilters.maxQty;
      if (activeFilters.areaCode.trim()) params.areaCode = activeFilters.areaCode.trim();
      if (activeFilters.maxDistanceKm) params.maxDistanceKm = activeFilters.maxDistanceKm;
      if (activeFilters.pickupFrom) params.pickupFrom = `${activeFilters.pickupFrom}T00:00:00`;
      if (activeFilters.pickupTo) params.pickupTo = `${activeFilters.pickupTo}T23:59:59`;
      if (activeFilters.mineOnly) params.mineOnly = true;

      const { data } = await api.get('/material-listings', { params });
      setPageData(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load material listings.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchListings(INITIAL_FILTERS, 0);
  }, [fetchListings]);

  const handleFilterChange = (e) => {
    const { name, value, type, checked } = e.target;
    setFilters((prev) => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value,
    }));
  };

  const handleSearch = (e) => {
    e.preventDefault();
    fetchListings(filters, 0);
  };

  const handleReset = () => {
    setFilters(INITIAL_FILTERS);
    fetchListings(INITIAL_FILTERS, 0);
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h2 className="fw-bold mb-1">Material Marketplace</h2>
          <p className="text-muted small mb-0">
            Search verified reusable offcuts, packaging, fixtures, and equipment across local partners.
          </p>
        </div>
        {user?.role === 'ORGANIZATION' && (
          <Link to="/listings/new" className="btn btn-success">
            <i className="bi bi-plus-circle me-2"></i>
            Post New Material
          </Link>
        )}
      </div>

      <div className="card border-0 shadow-sm mb-4">
        <div className="card-body">
          <form onSubmit={handleSearch}>
            <div className="row g-2 align-items-end">
              <div className="col-md-4">
                <label className="form-label small fw-semibold mb-1">Search Keywords</label>
                <input
                  type="text"
                  name="q"
                  className="form-control form-control-sm"
                  placeholder="Material, composition, location..."
                  value={filters.q}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Category</label>
                <select
                  name="category"
                  className="form-select form-select-sm"
                  value={filters.category}
                  onChange={handleFilterChange}
                >
                  <option value="">All Categories</option>
                  {MATERIAL_CATEGORIES.map((c) => (
                    <option key={c.value} value={c.value}>{c.label}</option>
                  ))}
                </select>
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Condition</label>
                <select
                  name="condition"
                  className="form-select form-select-sm"
                  value={filters.condition}
                  onChange={handleFilterChange}
                >
                  <option value="">All Grades</option>
                  {CONDITION_GRADES.map((g) => (
                    <option key={g.value} value={g.value}>{g.label}</option>
                  ))}
                </select>
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Min Qty</label>
                <input
                  type="number"
                  min="0"
                  step="any"
                  name="minQty"
                  className="form-control form-control-sm"
                  placeholder="e.g. 10"
                  value={filters.minQty}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Max Qty</label>
                <input
                  type="number"
                  min="0"
                  step="any"
                  name="maxQty"
                  className="form-control form-control-sm"
                  placeholder="e.g. 500"
                  value={filters.maxQty}
                  onChange={handleFilterChange}
                />
              </div>

              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Max Distance (km)</label>
                <input
                  type="number"
                  min="0"
                  step="1"
                  name="maxDistanceKm"
                  className="form-control form-control-sm"
                  placeholder="e.g. 25"
                  value={filters.maxDistanceKm}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Area Code</label>
                <input
                  type="text"
                  name="areaCode"
                  className="form-control form-control-sm"
                  placeholder="e.g. 560001"
                  value={filters.areaCode}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Pickup From</label>
                <input
                  type="date"
                  name="pickupFrom"
                  className="form-control form-control-sm"
                  value={filters.pickupFrom}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Pickup To</label>
                <input
                  type="date"
                  name="pickupTo"
                  className="form-control form-control-sm"
                  value={filters.pickupTo}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">Sort By</label>
                <select
                  name="sort"
                  className="form-select form-select-sm"
                  value={filters.sort}
                  onChange={handleFilterChange}
                >
                  <option value="newest">Newest First</option>
                  <option value="relevance">Relevance</option>
                </select>
              </div>
              <div className="col-md-2 d-flex gap-1">
                <button type="submit" className="btn btn-success btn-sm flex-grow-1">
                  <i className="bi bi-search me-1"></i> Filter
                </button>
                <button type="button" className="btn btn-outline-secondary btn-sm" onClick={handleReset}>
                  Reset
                </button>
              </div>
            </div>

            {user?.role === 'ORGANIZATION' && (
              <div className="form-check form-switch mt-2">
                <input
                  className="form-check-input"
                  type="checkbox"
                  id="mineOnlyToggle"
                  name="mineOnly"
                  checked={filters.mineOnly}
                  onChange={(e) => {
                    const updated = { ...filters, mineOnly: e.target.checked };
                    setFilters(updated);
                    fetchListings(updated, 0);
                  }}
                />
                <label className="form-check-label small" htmlFor="mineOnlyToggle">
                  Show only my organization&apos;s listings (including locked/paused)
                </label>
              </div>
            )}
          </form>
        </div>
      </div>

      {error && (
        <div className="alert alert-danger py-2 small" role="alert">
          <i className="bi bi-exclamation-triangle-fill me-2"></i>
          {error}
        </div>
      )}

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-success" role="status"></div>
        </div>
      ) : pageData.content.length === 0 ? (
        <div className="card border-0 shadow-sm text-center py-5">
          <div className="card-body">
            <i className="bi bi-inbox fs-1 text-muted d-block mb-2"></i>
            <h5 className="fw-bold">No matching materials found</h5>
            <p className="text-muted small mb-3">Try broadening your filters or resetting the search.</p>
            <button type="button" className="btn btn-outline-success btn-sm" onClick={handleReset}>
              Clear All Filters
            </button>
          </div>
        </div>
      ) : (
        <>
          <div className="d-flex justify-content-between align-items-center mb-2 small text-muted">
            <span>Showing {pageData.content.length} of {pageData.totalElements} listings</span>
            <span>Page {pageData.page + 1} of {Math.max(pageData.totalPages, 1)}</span>
          </div>

          <div className="row g-3">
            {pageData.content.map((item) => {
              const thumb = item.images?.[0]?.fileUrl;
              return (
                <div className="col-md-6 col-lg-4" key={item.id}>
                  <div className="card h-100 border-0 reloop-hover-card overflow-hidden">
                    {thumb ? (
                      <div className="reloop-listing-thumb-wrap">
                        <img
                          src={resolveImageUrl(thumb)}
                          alt={item.title}
                          className="card-img-top bg-light"
                          style={{ height: '185px', objectFit: 'cover' }}
                        />
                      </div>
                    ) : (
                      <div
                        className="bg-light d-flex flex-column align-items-center justify-content-center text-muted reloop-listing-thumb-wrap"
                        style={{ height: '185px' }}
                      >
                        <i className="bi bi-box-seam fs-1"></i>
                        <small>{formatCategory(item.category)}</small>
                      </div>
                    )}
                    <div className="card-body d-flex flex-column">
                      <div className="d-flex justify-content-between align-items-start gap-2 mb-2">
                        <span className="badge bg-success-subtle text-success border border-success-subtle">
                          {item.category}
                        </span>
                        <div className="d-flex gap-1">
                          <span className={`badge ${getConditionBadge(item.conditionGrade)}`}>
                            {formatCondition(item.conditionGrade)}
                          </span>
                          {item.status !== 'ACTIVE' && (
                            <span className="badge bg-dark">{item.status}</span>
                          )}
                        </div>
                      </div>

                      <h6 className="card-title fw-bold mb-1">{item.title}</h6>
                      <p className="small text-muted mb-2" style={{ minHeight: '2.5rem' }}>
                        {item.description.length > 95
                          ? `${item.description.slice(0, 95)}...`
                          : item.description}
                      </p>

                      <div className="small mb-2">
                        <div>
                          <strong className="text-success">
                            {item.availableQuantity} {item.unit}
                          </strong>{' '}
                          <span className="text-muted">available (of {item.quantity})</span>
                        </div>
                        <div className="text-muted">
                          <i className="bi bi-geo-alt me-1"></i>
                          {item.location}
                          {item.distanceKm !== null && item.distanceKm !== undefined && (
                            <span className="ms-1 badge bg-light text-dark border">
                              ~{item.distanceKm} km
                            </span>
                          )}
                        </div>
                        <div className="text-muted">
                          <i className="bi bi-building me-1"></i>
                          {item.supplierOrganizationName}
                          {item.supplierVerificationStatus === 'VERIFIED' && (
                            <i className="bi bi-patch-check-fill text-success ms-1" title="Verified Partner"></i>
                          )}
                        </div>
                        <div className="text-muted" style={{ fontSize: '0.78rem' }}>
                          <i className="bi bi-calendar-event me-1"></i>
                          Until {formatDateTime(item.pickupWindowEnd)}
                        </div>
                      </div>

                      <div className="mt-auto pt-2 d-flex gap-2">
                        <Link to={`/listings/${item.id}`} className="btn btn-outline-success btn-sm flex-grow-1">
                          View Details
                        </Link>
                        {(businessProfile?.id === item.supplierId || user?.id === item.supplierUserId) && item.editable && (
                          <Link to={`/listings/${item.id}/edit`} className="btn btn-outline-secondary btn-sm">
                            Edit
                          </Link>
                        )}
                      </div>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>

          {pageData.totalPages > 1 && (
            <nav className="mt-4 d-flex justify-content-center" aria-label="Listings pagination">
              <ul className="pagination pagination-sm mb-0">
                <li className={`page-item ${pageData.first ? 'disabled' : ''}`}>
                  <button
                    type="button"
                    className="page-link"
                    onClick={() => fetchListings(filters, pageData.page - 1)}
                    disabled={pageData.first}
                  >
                    Previous
                  </button>
                </li>
                {Array.from({ length: pageData.totalPages }, (_, idx) => (
                  <li key={idx} className={`page-item ${idx === pageData.page ? 'active' : ''}`}>
                    <button
                      type="button"
                      className="page-link"
                      onClick={() => fetchListings(filters, idx)}
                    >
                      {idx + 1}
                    </button>
                  </li>
                ))}
                <li className={`page-item ${pageData.last ? 'disabled' : ''}`}>
                  <button
                    type="button"
                    className="page-link"
                    onClick={() => fetchListings(filters, pageData.page + 1)}
                    disabled={pageData.last}
                  >
                    Next
                  </button>
                </li>
              </ul>
            </nav>
          )}
        </>
      )}
    </div>
  );
}

export default MarketplacePage;
