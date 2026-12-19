import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState({
    organizationName: '',
    businessType: '',
    serviceArea: '',
    areaCode: '',
    name: '',
    email: '',
    password: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [generalError, setGeneralError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const validateClient = () => {
    const errs = {};
    if (!form.organizationName.trim()) errs.organizationName = 'Organization name is required';
    if (!form.businessType.trim()) errs.businessType = 'Business type is required';
    if (!form.serviceArea.trim()) errs.serviceArea = 'Service area is required';
    if (!form.email.trim()) errs.email = 'Email is required';
    if (form.password.length < 8) errs.password = 'Password must be at least 8 characters';
    return errs;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setGeneralError('');
    const clientErrors = validateClient();
    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    setSubmitting(true);
    try {
      await register({
        organizationName: form.organizationName.trim(),
        businessType: form.businessType.trim(),
        serviceArea: form.serviceArea.trim(),
        areaCode: form.areaCode.trim() || null,
        name: form.name.trim() || form.organizationName.trim(),
        email: form.email.trim(),
        password: form.password,
      });
      navigate('/dashboard', { replace: true });
    } catch (err) {
      const data = err.response?.data;
      if (data?.fieldErrors) {
        setFieldErrors(data.fieldErrors);
      }
      setGeneralError(data?.message || 'Registration failed. Please check your details.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="row justify-content-center">
        <div className="col-lg-7">
          <div className="card reloop-auth-card border-0 border-top border-4 border-success">
            <div className="card-body p-4">
              <div className="d-flex justify-content-between align-items-center mb-1">
                <h3 className="fw-bold mb-0">Register Organization</h3>
                <span className="badge bg-success-subtle text-success border border-success-subtle">
                  ORGANIZATION
                </span>
              </div>
              <p className="text-muted small mb-4">
                One organization account lets your team post surplus materials (as supplier) and request materials from other organizations (as buyer).
                Verifier accounts are created by system administrators only.
              </p>

              {generalError && (
                <div className="alert alert-danger py-2 small" role="alert">
                  <i className="bi bi-exclamation-triangle-fill me-2"></i>
                  {generalError}
                </div>
              )}

              <form onSubmit={handleSubmit} noValidate>
                <div className="row g-3">
                  <div className="col-md-6">
                    <label htmlFor="regOrg" className="form-label fw-semibold">Organization Name *</label>
                    <input
                      id="regOrg"
                      name="organizationName"
                      type="text"
                      placeholder="e.g., GreenCraft Studio"
                      className={`form-control ${fieldErrors.organizationName ? 'is-invalid' : ''}`}
                      value={form.organizationName}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.organizationName && (
                      <div className="invalid-feedback">{fieldErrors.organizationName}</div>
                    )}
                  </div>

                  <div className="col-md-6">
                    <label htmlFor="regType" className="form-label fw-semibold">Business Type *</label>
                    <input
                      id="regType"
                      name="businessType"
                      type="text"
                      placeholder="e.g., Manufacturer, Makerspace"
                      className={`form-control ${fieldErrors.businessType ? 'is-invalid' : ''}`}
                      value={form.businessType}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.businessType && (
                      <div className="invalid-feedback">{fieldErrors.businessType}</div>
                    )}
                  </div>

                  <div className="col-md-8">
                    <label htmlFor="regArea" className="form-label fw-semibold">Service Area *</label>
                    <input
                      id="regArea"
                      name="serviceArea"
                      type="text"
                      placeholder="e.g., East Industrial Zone"
                      className={`form-control ${fieldErrors.serviceArea ? 'is-invalid' : ''}`}
                      value={form.serviceArea}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.serviceArea && (
                      <div className="invalid-feedback">{fieldErrors.serviceArea}</div>
                    )}
                  </div>

                  <div className="col-md-4">
                    <label htmlFor="regAreaCode" className="form-label fw-semibold">Area Code</label>
                    <input
                      id="regAreaCode"
                      name="areaCode"
                      type="text"
                      placeholder="560001"
                      className="form-control"
                      value={form.areaCode}
                      onChange={handleChange}
                    />
                  </div>

                  <div className="col-md-6">
                    <label htmlFor="regEmail" className="form-label fw-semibold">Organization Email *</label>
                    <input
                      id="regEmail"
                      name="email"
                      type="email"
                      placeholder="contact@organization.local"
                      className={`form-control ${fieldErrors.email ? 'is-invalid' : ''}`}
                      value={form.email}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.email && <div className="invalid-feedback">{fieldErrors.email}</div>}
                  </div>

                  <div className="col-md-6">
                    <label htmlFor="regPassword" className="form-label fw-semibold">Password (min 8 chars) *</label>
                    <input
                      id="regPassword"
                      name="password"
                      type="password"
                      className={`form-control ${fieldErrors.password ? 'is-invalid' : ''}`}
                      value={form.password}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.password && <div className="invalid-feedback">{fieldErrors.password}</div>}
                  </div>

                  <div className="col-12">
                    <label htmlFor="regName" className="form-label fw-semibold">
                      Contact Person Name <span className="text-muted fw-normal small">(optional — defaults to organization name)</span>
                    </label>
                    <input
                      id="regName"
                      name="name"
                      type="text"
                      className={`form-control ${fieldErrors.name ? 'is-invalid' : ''}`}
                      value={form.name}
                      onChange={handleChange}
                    />
                    {fieldErrors.name && <div className="invalid-feedback">{fieldErrors.name}</div>}
                  </div>
                </div>

                <button
                  type="submit"
                  className="btn btn-success w-100 mt-4 fw-semibold"
                  disabled={submitting}
                >
                  {submitting ? 'Creating Organization Account...' : 'Create Organization Account'}
                </button>
              </form>

              <div className="text-center small mt-3">
                Already registered? <Link to="/login">Sign in</Link>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default RegisterPage;
