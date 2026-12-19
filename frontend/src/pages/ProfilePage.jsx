import React, { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { formatRole } from '../constants/materials';

function ProfilePage() {
  const { user, businessProfile, updateProfile, updateCredentials } = useAuth();
  const isVerifier = user?.role === 'VERIFIER';

  const [form, setForm] = useState({
    name: '',
    organizationName: '',
    businessType: '',
    serviceArea: '',
    areaCode: '',
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [statusMsg, setStatusMsg] = useState('');
  const [errorMsg, setErrorMsg] = useState('');
  const [saving, setSaving] = useState(false);

  const [credForm, setCredForm] = useState({
    newEmail: '',
    newPassword: '',
    confirmNewPassword: '',
    currentPassword: '',
  });
  const [credFieldErrors, setCredFieldErrors] = useState({});
  const [credStatusMsg, setCredStatusMsg] = useState('');
  const [credErrorMsg, setCredErrorMsg] = useState('');
  const [savingCreds, setSavingCreds] = useState(false);

  useEffect(() => {
    if (user && businessProfile) {
      setForm({
        name: user.name || '',
        organizationName: businessProfile.organizationName || '',
        businessType: businessProfile.businessType || '',
        serviceArea: businessProfile.serviceArea || '',
        areaCode: businessProfile.areaCode || '',
      });
    }
  }, [user, businessProfile]);

  useEffect(() => {
    if (user?.email) {
      setCredForm((prev) => ({
        ...prev,
        newEmail: user.email,
      }));
    }
  }, [user?.email]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const handleCredChange = (e) => {
    const { name, value } = e.target;
    setCredForm((prev) => ({ ...prev, [name]: value }));
    setCredFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setStatusMsg('');
    setErrorMsg('');
    setSaving(true);
    try {
      await updateProfile({
        ...form,
        areaCode: form.areaCode.trim() || null,
      });
      setStatusMsg('Profile details updated successfully.');
    } catch (err) {
      const data = err.response?.data;
      if (data?.fieldErrors) setFieldErrors(data.fieldErrors);
      setErrorMsg(data?.message || 'Unable to update profile.');
    } finally {
      setSaving(false);
    }
  };

  const handleCredentialsSubmit = async (e) => {
    e.preventDefault();
    setCredStatusMsg('');
    setCredErrorMsg('');
    setCredFieldErrors({});

    const trimmedEmail = credForm.newEmail.trim();
    const currentEmail = (user?.email || '').trim().toLowerCase();
    const emailChanged = Boolean(trimmedEmail) && trimmedEmail.toLowerCase() !== currentEmail;
    const passwordChanged = Boolean(credForm.newPassword);

    if (!trimmedEmail) {
      setCredFieldErrors({ newEmail: 'Email is required' });
      setCredErrorMsg('Email address cannot be blank.');
      return;
    }

    if (!emailChanged && !passwordChanged) {
      setCredErrorMsg('Change your email address or enter a new password to update.');
      return;
    }

    if (passwordChanged) {
      if (credForm.newPassword.length < 8) {
        setCredFieldErrors({ newPassword: 'New password must be between 8 and 100 characters' });
        setCredErrorMsg('New password must be at least 8 characters.');
        return;
      }
      if (credForm.newPassword !== credForm.confirmNewPassword) {
        setCredFieldErrors({ confirmNewPassword: 'Passwords do not match' });
        setCredErrorMsg('New password and confirmation do not match.');
        return;
      }
    }

    if (!credForm.currentPassword) {
      setCredFieldErrors({ currentPassword: 'Current password is required' });
      setCredErrorMsg('Enter your current password to confirm these changes.');
      return;
    }

    setSavingCreds(true);
    try {
      const updated = await updateCredentials({
        currentPassword: credForm.currentPassword,
        newEmail: emailChanged ? trimmedEmail : null,
        newPassword: passwordChanged ? credForm.newPassword : null,
      });

      setCredForm({
        newEmail: updated?.user?.email || trimmedEmail,
        newPassword: '',
        confirmNewPassword: '',
        currentPassword: '',
      });

      if (emailChanged && passwordChanged) {
        setCredStatusMsg('Login email and password updated successfully.');
      } else if (emailChanged) {
        setCredStatusMsg('Login email updated successfully.');
      } else {
        setCredStatusMsg('Password updated successfully.');
      }
    } catch (err) {
      const data = err.response?.data;
      if (data?.fieldErrors) setCredFieldErrors(data.fieldErrors);
      setCredErrorMsg(data?.message || 'Unable to update email or password.');
    } finally {
      setSavingCreds(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="row justify-content-center g-4">
        <div className="col-lg-8">
          <div className={`card reloop-auth-card border-0 border-top border-4 mb-4 ${isVerifier ? 'border-dark' : 'border-success'}`}>
            <div className="card-body p-4">
              <div className="d-flex justify-content-between align-items-center mb-3">
                <h4 className="fw-bold mb-0">
                  {isVerifier ? 'Verifier Profile Settings' : 'Organization Profile'}
                </h4>
                <div className="d-flex gap-2">
                  <span className={`badge ${isVerifier ? 'bg-dark' : 'bg-success'}`}>
                    {formatRole(user?.role)}
                  </span>
                  <span className="badge bg-secondary">{businessProfile?.verificationStatus}</span>
                </div>
              </div>
              <p className="text-muted small mb-4">
                Signed in as <strong>{user?.email}</strong>. Role and verification status are managed by the platform.
              </p>

              {statusMsg && <div className="alert alert-success py-2 small">{statusMsg}</div>}
              {errorMsg && <div className="alert alert-danger py-2 small">{errorMsg}</div>}

              <form onSubmit={handleSubmit}>
                <div className="row g-3">
                  <div className="col-md-6">
                    <label className="form-label fw-semibold">
                      {isVerifier ? 'Verifier Name' : 'Contact Name'}
                    </label>
                    <input
                      name="name"
                      type="text"
                      className={`form-control ${fieldErrors.name ? 'is-invalid' : ''}`}
                      value={form.name}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.name && <div className="invalid-feedback">{fieldErrors.name}</div>}
                  </div>

                  <div className="col-md-6">
                    <label className="form-label fw-semibold">
                      {isVerifier ? 'Reviewer Unit / Organization' : 'Organization Name'}
                    </label>
                    <input
                      name="organizationName"
                      type="text"
                      className={`form-control ${fieldErrors.organizationName ? 'is-invalid' : ''}`}
                      value={form.organizationName}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.organizationName && <div className="invalid-feedback">{fieldErrors.organizationName}</div>}
                  </div>

                  <div className="col-md-4">
                    <label className="form-label fw-semibold">
                      {isVerifier ? 'Assurance Scope' : 'Business Type'}
                    </label>
                    <input
                      name="businessType"
                      type="text"
                      className={`form-control ${fieldErrors.businessType ? 'is-invalid' : ''}`}
                      value={form.businessType}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.businessType && <div className="invalid-feedback">{fieldErrors.businessType}</div>}
                  </div>

                  <div className="col-md-5">
                    <label className="form-label fw-semibold">Service Area</label>
                    <input
                      name="serviceArea"
                      type="text"
                      className={`form-control ${fieldErrors.serviceArea ? 'is-invalid' : ''}`}
                      value={form.serviceArea}
                      onChange={handleChange}
                      required
                    />
                    {fieldErrors.serviceArea && <div className="invalid-feedback">{fieldErrors.serviceArea}</div>}
                  </div>

                  <div className="col-md-3">
                    <label className="form-label fw-semibold">Area Code</label>
                    <input
                      name="areaCode"
                      type="text"
                      className="form-control"
                      value={form.areaCode}
                      onChange={handleChange}
                    />
                  </div>
                </div>

                <button type="submit" className="btn btn-success mt-4" disabled={saving}>
                  {saving ? 'Saving...' : 'Save Profile Details'}
                </button>
              </form>
            </div>
          </div>

          <div className="card reloop-auth-card border-0">
            <div className="card-body p-4">
              <div className="d-flex justify-content-between align-items-center mb-2">
                <h5 className="fw-bold mb-0">
                  <i className="bi bi-shield-lock me-2 text-success"></i>
                  Login Email &amp; Password
                </h5>
                <span className="badge text-bg-light border">Account Security</span>
              </div>
              <p className="text-muted small mb-4">
                Change your sign-in email address, your password, or both. Your current password is required to confirm changes.
              </p>

              {credStatusMsg && (
                <div className="alert alert-success py-2 small" role="alert">
                  <i className="bi bi-check-circle-fill me-2"></i>
                  {credStatusMsg}
                </div>
              )}
              {credErrorMsg && (
                <div className="alert alert-danger py-2 small" role="alert">
                  <i className="bi bi-exclamation-triangle-fill me-2"></i>
                  {credErrorMsg}
                </div>
              )}

              <form onSubmit={handleCredentialsSubmit} noValidate>
                <div className="row g-3">
                  <div className="col-12">
                    <label htmlFor="profileNewEmail" className="form-label fw-semibold">
                      Login Email Address
                    </label>
                    <input
                      id="profileNewEmail"
                      name="newEmail"
                      type="email"
                      className={`form-control ${credFieldErrors.newEmail ? 'is-invalid' : ''}`}
                      value={credForm.newEmail}
                      onChange={handleCredChange}
                      placeholder="name@reloop.local"
                      required
                    />
                    {credFieldErrors.newEmail && (
                      <div className="invalid-feedback">{credFieldErrors.newEmail}</div>
                    )}
                  </div>

                  <div className="col-md-6">
                    <label htmlFor="profileNewPassword" className="form-label fw-semibold">
                      New Password
                    </label>
                    <input
                      id="profileNewPassword"
                      name="newPassword"
                      type="password"
                      className={`form-control ${credFieldErrors.newPassword ? 'is-invalid' : ''}`}
                      value={credForm.newPassword}
                      onChange={handleCredChange}
                      placeholder="Leave blank to keep current password"
                    />
                    {credFieldErrors.newPassword && (
                      <div className="invalid-feedback">{credFieldErrors.newPassword}</div>
                    )}
                    <div className="form-text">Minimum 8 characters when setting a new password.</div>
                  </div>

                  <div className="col-md-6">
                    <label htmlFor="profileConfirmPassword" className="form-label fw-semibold">
                      Confirm New Password
                    </label>
                    <input
                      id="profileConfirmPassword"
                      name="confirmNewPassword"
                      type="password"
                      className={`form-control ${credFieldErrors.confirmNewPassword ? 'is-invalid' : ''}`}
                      value={credForm.confirmNewPassword}
                      onChange={handleCredChange}
                      placeholder="Re-enter new password"
                    />
                    {credFieldErrors.confirmNewPassword && (
                      <div className="invalid-feedback">{credFieldErrors.confirmNewPassword}</div>
                    )}
                  </div>

                  <div className="col-12">
                    <label htmlFor="profileCurrentPassword" className="form-label fw-semibold">
                      Current Password <span className="text-danger">*</span>
                    </label>
                    <input
                      id="profileCurrentPassword"
                      name="currentPassword"
                      type="password"
                      className={`form-control ${credFieldErrors.currentPassword ? 'is-invalid' : ''}`}
                      value={credForm.currentPassword}
                      onChange={handleCredChange}
                      placeholder="Enter current password to confirm"
                      required
                    />
                    {credFieldErrors.currentPassword && (
                      <div className="invalid-feedback">{credFieldErrors.currentPassword}</div>
                    )}
                  </div>
                </div>

                <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-4">
                  <button type="submit" className="btn btn-dark" disabled={savingCreds}>
                    {savingCreds ? 'Updating...' : 'Update Email / Password'}
                  </button>
                  <span className="text-muted small">
                    You stay signed in after updating; use your new credentials on future logins.
                  </span>
                </div>
              </form>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default ProfilePage;
