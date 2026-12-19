import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import { MATERIAL_CATEGORIES, formatDateTime } from '../constants/materials';

const EXCHANGE_STATUSES = [
  'RESERVED',
  'SCHEDULED',
  'IN_HANDOVER',
  'DISPUTED',
  'VERIFIED',
  'CANCELLED',
];

const INITIAL_FILTERS = {
  fromDate: '',
  toDate: '',
  category: '',
  status: '',
  myOrgOnly: false,
};

function CircularityDashboardPage() {
  const { user } = useAuth();
  const [filters, setFilters] = useState(INITIAL_FILTERS);
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [exporting, setExporting] = useState(false);
  const [error, setError] = useState('');

  const buildParams = (active) => {
    const params = {};
    if (active.fromDate) params.fromDate = active.fromDate;
    if (active.toDate) params.toDate = active.toDate;
    if (active.category) params.category = active.category;
    if (active.status) params.status = active.status;
    if (active.myOrgOnly) params.myOrgOnly = true;
    return params;
  };

  const fetchReport = useCallback(async (activeFilters) => {
    setLoading(true);
    setError('');
    try {
      const { data } = await api.get('/reports/circularity', {
        params: buildParams(activeFilters),
      });
      setReport(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load circularity report.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchReport(INITIAL_FILTERS);
  }, [fetchReport]);

  const handleFilterChange = (e) => {
    const { name, value, type, checked } = e.target;
    setFilters((prev) => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value,
    }));
  };

  const handleApply = (e) => {
    e.preventDefault();
    fetchReport(filters);
  };

  const handleReset = () => {
    setFilters(INITIAL_FILTERS);
    fetchReport(INITIAL_FILTERS);
  };

  const handleExportCsv = async () => {
    setExporting(true);
    setError('');
    try {
      const response = await api.get('/reports/circularity/export', {
        params: buildParams(filters),
        responseType: 'blob',
      });
      const blob = new Blob([response.data], { type: 'text/csv;charset=utf-8;' });
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', 'reloop-circularity-report.csv');
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to export CSV report.');
    } finally {
      setExporting(false);
    }
  };

  const summary = report?.summary;
  const categoryChartData = (report?.byCategory || []).map((c) => ({
    category: c.category,
    Listed: Number(c.listedQuantity || 0),
    Requested: Number(c.requestedQuantity || 0),
    Reserved: Number(c.reservedQuantity || 0),
    Verified: Number(c.verifiedExchangedQuantity || 0),
  }));

  const periodChartData = (report?.byPeriod || []).map((p) => ({
    period: p.period,
    Listed: Number(p.listedQuantity || 0),
    Reserved: Number(p.reservedQuantity || 0),
    Verified: Number(p.verifiedExchangedQuantity || 0),
    SubmittedEvents: p.submittedEventsCount,
    VerifiedEvents: p.verifiedEventsCount,
  }));

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
        <div>
          <span className="badge bg-success-subtle text-success border border-success-subtle mb-1">
            SDG 9 & SDG 12 Measurable Activity Ledger
          </span>
          <h2 className="fw-bold mb-1">Circularity Dashboard & Reports</h2>
          <p className="text-muted small mb-0">
            Track listed, requested, reserved, and strictly verified exchanged material quantities by category, period, and status.
          </p>
        </div>
        <button
          type="button"
          className="btn btn-success"
          onClick={handleExportCsv}
          disabled={exporting || loading}
        >
          <i className="bi bi-file-earmark-spreadsheet me-2"></i>
          {exporting ? 'Exporting CSV...' : 'Export CSV'}
        </button>
      </div>

      {/* Filters */}
      <div className="card border-0 shadow-sm mb-4">
        <div className="card-body">
          <form onSubmit={handleApply}>
            <div className="row g-2 align-items-end">
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">From Date</label>
                <input
                  type="date"
                  name="fromDate"
                  className="form-control form-control-sm"
                  value={filters.fromDate}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-2">
                <label className="form-label small fw-semibold mb-1">To Date</label>
                <input
                  type="date"
                  name="toDate"
                  className="form-control form-control-sm"
                  value={filters.toDate}
                  onChange={handleFilterChange}
                />
              </div>
              <div className="col-md-3">
                <label className="form-label small fw-semibold mb-1">Material Category</label>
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
                <label className="form-label small fw-semibold mb-1">Exchange Status</label>
                <select
                  name="status"
                  className="form-select form-select-sm"
                  value={filters.status}
                  onChange={handleFilterChange}
                >
                  <option value="">All Statuses</option>
                  {EXCHANGE_STATUSES.map((st) => (
                    <option key={st} value={st}>{st}</option>
                  ))}
                </select>
              </div>
              <div className="col-md-3 d-flex gap-2">
                <button type="submit" className="btn btn-primary btn-sm flex-grow-1">
                  Apply Filters
                </button>
                <button type="button" className="btn btn-outline-secondary btn-sm" onClick={handleReset}>
                  Reset
                </button>
              </div>
            </div>

            {user?.role !== 'VERIFIER' && (
              <div className="form-check form-switch mt-2">
                <input
                  className="form-check-input"
                  type="checkbox"
                  id="myOrgReportSwitch"
                  name="myOrgOnly"
                  checked={filters.myOrgOnly}
                  onChange={(e) => {
                    const updated = { ...filters, myOrgOnly: e.target.checked };
                    setFilters(updated);
                    fetchReport(updated);
                  }}
                />
                <label className="form-check-label small" htmlFor="myOrgReportSwitch">
                  Restrict report to my organization&apos;s listings & exchanges only
                </label>
              </div>
            )}
          </form>
        </div>
      </div>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}

      {loading ? (
        <div className="text-center py-5">
          <div className="spinner-border text-success" role="status"></div>
        </div>
      ) : report && (
        <>
          {/* KPI Summary Cards — Verified strictly separated from Listed/Requested/Reserved */}
          <div className="row g-3 mb-4">
            <div className="col-sm-6 col-lg-3">
              <div className="card border-0 reloop-kpi-card reloop-hover-card border-top border-success border-4 h-100">
                <div className="card-body">
                  <div className="text-muted small fw-semibold">Verified Exchanged Qty</div>
                  <div className="display-6 fw-bold text-success">{summary.verifiedExchangedQuantity}</div>
                  <div className="small text-secondary">
                    Strictly <strong>{summary.verifiedEventsCount}</strong> VERIFIED exchange(s)
                  </div>
                </div>
              </div>
            </div>
            <div className="col-sm-6 col-lg-3">
              <div className="card border-0 reloop-kpi-card reloop-hover-card border-top border-warning border-4 h-100">
                <div className="card-body">
                  <div className="text-muted small fw-semibold">Reserved / In-Progress Qty</div>
                  <div className="display-6 fw-bold text-dark">{summary.reservedQuantity}</div>
                  <div className="small text-secondary">
                    Accepted &amp; locked (Disputed: <strong>{summary.disputedEventsCount}</strong>)
                  </div>
                </div>
              </div>
            </div>
            <div className="col-sm-6 col-lg-3">
              <div className="card border-0 reloop-kpi-card reloop-hover-card border-top border-primary border-4 h-100">
                <div className="card-body">
                  <div className="text-muted small fw-semibold">Listed Material Qty</div>
                  <div className="display-6 fw-bold text-primary">{summary.listedQuantity}</div>
                  <div className="small text-secondary">
                    Across <strong>{summary.listingsCount}</strong> listing(s) (Avail: {summary.availableQuantity})
                  </div>
                </div>
              </div>
            </div>
            <div className="col-sm-6 col-lg-3">
              <div className="card border-0 reloop-kpi-card reloop-hover-card border-top border-info border-4 h-100">
                <div className="card-body">
                  <div className="text-muted small fw-semibold">Event Funnel (Requests)</div>
                  <div className="fs-4 fw-bold text-info-emphasis mt-1">
                    {summary.submittedEventsCount} → {summary.approvedEventsCount} → {summary.verifiedEventsCount}
                  </div>
                  <div className="small text-secondary">
                    Submitted → Approved → Verified ({summary.requestedQuantity} req qty)
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Charts */}
          <div className="row g-3 mb-4">
            <div className="col-lg-6">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-header bg-white fw-bold small">
                  Quantities by Material Category (Listed vs Reserved vs Verified)
                </div>
                <div className="card-body" style={{ height: '310px' }}>
                  {categoryChartData.length === 0 ? (
                    <div className="text-muted small text-center pt-5">No category data for selected filters.</div>
                  ) : (
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={categoryChartData}>
                        <CartesianGrid strokeDasharray="3 3" />
                        <XAxis dataKey="category" tick={{ fontSize: 11 }} />
                        <YAxis tick={{ fontSize: 11 }} />
                        <Tooltip />
                        <Legend wrapperStyle={{ fontSize: '12px' }} />
                        <Bar dataKey="Listed" fill="#0d6efd" />
                        <Bar dataKey="Requested" fill="#6f42c1" />
                        <Bar dataKey="Reserved" fill="#ffc107" />
                        <Bar dataKey="Verified" fill="#198754" />
                      </BarChart>
                    </ResponsiveContainer>
                  )}
                </div>
              </div>
            </div>

            <div className="col-lg-6">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-header bg-white fw-bold small">
                  Activity Trend Over Time (By Date)
                </div>
                <div className="card-body" style={{ height: '310px' }}>
                  {periodChartData.length === 0 ? (
                    <div className="text-muted small text-center pt-5">No time-series data for selected filters.</div>
                  ) : (
                    <ResponsiveContainer width="100%" height="100%">
                      <AreaChart data={periodChartData}>
                        <CartesianGrid strokeDasharray="3 3" />
                        <XAxis dataKey="period" tick={{ fontSize: 11 }} />
                        <YAxis tick={{ fontSize: 11 }} />
                        <Tooltip />
                        <Legend wrapperStyle={{ fontSize: '12px' }} />
                        <Area type="monotone" dataKey="Listed" stroke="#0d6efd" fill="#cfe2ff" />
                        <Area type="monotone" dataKey="Reserved" stroke="#fd7e14" fill="#ffe5d0" />
                        <Area type="monotone" dataKey="Verified" stroke="#198754" fill="#d1e7dd" />
                      </AreaChart>
                    </ResponsiveContainer>
                  )}
                </div>
              </div>
            </div>
          </div>

          {/* Breakdown by Status & Exchange Audit Ledger */}
          <div className="row g-3 mb-4">
            <div className="col-lg-4">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-header bg-white fw-bold small">Exchange Status Breakdown</div>
                <div className="card-body p-0">
                  <div className="table-responsive">
                    <table className="table table-sm mb-0 small">
                      <thead className="table-light">
                        <tr>
                          <th>Status</th>
                          <th className="text-end">Count</th>
                          <th className="text-end">Agreed</th>
                          <th className="text-end">Verified</th>
                        </tr>
                      </thead>
                      <tbody>
                        {report.byStatus.map((row) => (
                          <tr key={row.status}>
                            <td className="fw-semibold">{row.status}</td>
                            <td className="text-end">{row.count}</td>
                            <td className="text-end">{row.agreedQuantity}</td>
                            <td className="text-end text-success fw-semibold">{row.verifiedQuantity}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              </div>
            </div>

            <div className="col-lg-8">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-header bg-white fw-bold small">
                  Recorded Material Exchanges ({report.records.length})
                </div>
                <div className="card-body p-0">
                  {report.records.length === 0 ? (
                    <div className="p-4 text-center text-muted small">No exchange records match the selected filters.</div>
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm table-hover mb-0 small align-middle">
                        <thead className="table-light">
                          <tr>
                            <th>ID</th>
                            <th>Material</th>
                            <th>Category</th>
                            <th>Partners</th>
                            <th className="text-end">Agreed</th>
                            <th className="text-end">Verified</th>
                            <th>Status</th>
                            <th>Confirmed</th>
                          </tr>
                        </thead>
                        <tbody>
                          {report.records.map((rec) => (
                            <tr key={rec.exchangeId}>
                              <td>#{rec.exchangeId}</td>
                              <td>
                                <Link to={`/listings/${rec.listingId}`} className="text-decoration-none fw-semibold">
                                  {rec.listingTitle}
                                </Link>
                              </td>
                              <td>{rec.category}</td>
                              <td className="text-muted">
                                {rec.supplierOrganization} → {rec.buyerOrganization}
                              </td>
                              <td className="text-end">{rec.agreedQty} {rec.unit}</td>
                              <td className="text-end fw-bold text-success">
                                {rec.verifiedQty !== null && rec.verifiedQty !== undefined
                                  ? `${rec.verifiedQty} ${rec.unit}`
                                  : '—'}
                              </td>
                              <td>
                                <span className={`badge ${rec.status === 'VERIFIED' ? 'bg-success' : rec.status === 'DISPUTED' ? 'bg-danger' : 'bg-secondary'}`}>
                                  {rec.status}
                                </span>
                              </td>
                              <td className="text-muted">{formatDateTime(rec.confirmedAt)}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>

          <div className="alert alert-light border shadow-sm small mb-0">
            <i className="bi bi-info-circle-fill text-success me-2"></i>
            <strong>Measurement Boundary &amp; SDG Assumptions:</strong> {report.methodologyNote}
          </div>
        </>
      )}
    </div>
  );
}

export default CircularityDashboardPage;
