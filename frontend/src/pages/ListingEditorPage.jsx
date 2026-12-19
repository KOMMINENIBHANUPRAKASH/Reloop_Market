import React, { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import api from '../services/api';
import {
  CONDITION_GRADES,
  MATERIAL_CATEGORIES,
  MATERIAL_UNITS,
  resolveImageUrl,
} from '../constants/materials';

const MAX_IMAGES_PER_LISTING = 5;
const MAX_IMAGE_SIZE_MB = 10;
const MAX_IMAGE_SIZE_BYTES = MAX_IMAGE_SIZE_MB * 1024 * 1024;
const ALLOWED_IMAGE_MIMES = new Set([
  'image/jpeg',
  'image/jpg',
  'image/pjpeg',
  'image/png',
  'image/x-png',
  'image/webp',
  'image/gif',
]);
const ALLOWED_IMAGE_EXTENSIONS = ['.jpg', '.jpeg', '.jfif', '.png', '.webp', '.gif'];

function toInputDateTime(dt) {
  if (!dt) return '';
  return dt.length >= 16 ? dt.slice(0, 16) : dt;
}

function isSupportedImageFile(file) {
  const name = (file.name || '').toLowerCase();
  const mime = (file.type || '').toLowerCase();
  const hasAllowedExt = ALLOWED_IMAGE_EXTENSIONS.some((ext) => name.endsWith(ext));
  const hasAllowedMime = ALLOWED_IMAGE_MIMES.has(mime);
  return hasAllowedExt || hasAllowedMime;
}

function formatFileSize(bytes) {
  if (!bytes) return '0 KB';
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function getApiErrorMessage(err, fallback) {
  if (!err?.response) {
    return 'Cannot reach the backend server (http://localhost:8080). Make sure the Spring Boot backend is running.';
  }
  const data = err.response.data;
  if (data?.fieldErrors && Object.keys(data.fieldErrors).length > 0) {
    const details = Object.values(data.fieldErrors).join('; ');
    return data.message ? `${data.message}: ${details}` : details;
  }
  return data?.message || fallback;
}

const EMPTY_FORM = {
  title: '',
  category: 'WOOD',
  description: '',
  composition: '',
  dimensions: '',
  quantity: '',
  unit: 'KG',
  conditionGrade: 'GOOD',
  location: '',
  areaCode: '',
  pickupTerms: '',
  pickupWindowStart: '',
  pickupWindowEnd: '',
};

function ListingEditorPage() {
  const { id } = useParams();
  const isRouteEdit = Boolean(id);
  const navigate = useNavigate();
  const errorAlertRef = useRef(null);

  const [form, setForm] = useState(EMPTY_FORM);
  const [savedListingId, setSavedListingId] = useState(id || null);
  const [selectedItems, setSelectedItems] = useState([]);
  const [existingImages, setExistingImages] = useState([]);
  const [editable, setEditable] = useState(true);
  const [listingStatus, setListingStatus] = useState('ACTIVE');
  const [fieldErrors, setFieldErrors] = useState({});
  const [photoError, setPhotoError] = useState('');
  const [generalError, setGeneralError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');
  const [loading, setLoading] = useState(isRouteEdit);
  const [saving, setSaving] = useState(false);

  const selectedItemsRef = useRef(selectedItems);
  selectedItemsRef.current = selectedItems;

  useEffect(() => {
    return () => {
      selectedItemsRef.current.forEach((item) => URL.revokeObjectURL(item.previewUrl));
    };
  }, []);

  useEffect(() => {
    setSavedListingId(id || null);
    setSelectedItems((prev) => {
      prev.forEach((item) => URL.revokeObjectURL(item.previewUrl));
      return [];
    });
    setFieldErrors({});
    setPhotoError('');
    setGeneralError('');
    setSuccessMsg('');

    if (!id) {
      setForm(EMPTY_FORM);
      setExistingImages([]);
      setEditable(true);
      setListingStatus('ACTIVE');
      setLoading(false);
      return;
    }

    let active = true;
    setLoading(true);
    api.get(`/material-listings/${id}`)
      .then(({ data }) => {
        if (!active) return;
        setForm({
          title: data.title || '',
          category: data.category || 'WOOD',
          description: data.description || '',
          composition: data.composition || '',
          dimensions: data.dimensions || '',
          quantity: data.quantity ?? '',
          unit: data.unit || 'KG',
          conditionGrade: data.conditionGrade || 'GOOD',
          location: data.location || '',
          areaCode: data.areaCode || '',
          pickupTerms: data.pickupTerms || '',
          pickupWindowStart: toInputDateTime(data.pickupWindowStart),
          pickupWindowEnd: toInputDateTime(data.pickupWindowEnd),
        });
        setExistingImages(data.images || []);
        setEditable(Boolean(data.editable));
        setListingStatus(data.status || 'ACTIVE');
      })
      .catch((err) => {
        if (active) setGeneralError(getApiErrorMessage(err, 'Unable to load listing.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [id]);

  const activeListingId = savedListingId || id;
  const effectiveIsEdit = Boolean(activeListingId);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({
      ...prev,
      [name]: undefined,
      validPickupWindow: name === 'pickupWindowStart' || name === 'pickupWindowEnd' ? undefined : prev.validPickupWindow,
    }));
  };

  const handleFileChange = (e) => {
    const pickedFiles = Array.from(e.target.files || []);
    e.target.value = '';
    if (pickedFiles.length === 0) return;

    const errors = [];
    const accepted = [];
    let currentTotal = existingImages.length + selectedItems.length;

    for (const file of pickedFiles) {
      if (file.size === 0) {
        errors.push(`'${file.name}' is empty (0 bytes).`);
        continue;
      }
      if (!isSupportedImageFile(file)) {
        errors.push(`'${file.name}' is not a supported image format (use JPEG, PNG, WEBP, or GIF).`);
        continue;
      }
      if (file.size > MAX_IMAGE_SIZE_BYTES) {
        errors.push(`'${file.name}' is ${formatFileSize(file.size)}, which exceeds the ${MAX_IMAGE_SIZE_MB} MB limit.`);
        continue;
      }
      const alreadySelected = selectedItems.some(
        (item) => item.file.name === file.name && item.file.size === file.size
      ) || accepted.some(
        (item) => item.file.name === file.name && item.file.size === file.size
      );
      if (alreadySelected) {
        continue;
      }
      if (currentTotal >= MAX_IMAGES_PER_LISTING) {
        errors.push(`Maximum ${MAX_IMAGES_PER_LISTING} photos allowed per listing; extra file '${file.name}' skipped.`);
        continue;
      }
      currentTotal += 1;
      accepted.push({
        key: `${file.name}-${file.size}-${Date.now()}-${Math.random()}`,
        file,
        previewUrl: URL.createObjectURL(file),
      });
    }

    if (accepted.length > 0) {
      setSelectedItems((prev) => [...prev, ...accepted]);
    }
    setPhotoError(errors.join(' '));
  };

  const handleRemoveSelectedItem = (key) => {
    setSelectedItems((prev) => {
      const target = prev.find((item) => item.key === key);
      if (target) URL.revokeObjectURL(target.previewUrl);
      return prev.filter((item) => item.key !== key);
    });
    setPhotoError('');
  };

  const handleDeleteExistingImage = async (imageId) => {
    if (!activeListingId) return;
    setGeneralError('');
    try {
      await api.delete(`/material-listings/${activeListingId}/images/${imageId}`);
      setExistingImages((prev) => prev.filter((img) => img.id !== imageId));
      setSuccessMsg('Image removed.');
    } catch (err) {
      setGeneralError(getApiErrorMessage(err, 'Failed to delete image.'));
    }
  };

  const validateBeforeSubmit = () => {
    const errs = {};
    if (!form.title.trim()) errs.title = 'Title is required.';
    if (!form.description.trim()) errs.description = 'Description is required.';
    if (!form.composition.trim()) errs.composition = 'Material composition is required.';

    const qtyStr = String(form.quantity ?? '').trim();
    const qtyNum = Number(qtyStr);
    if (!qtyStr || Number.isNaN(qtyNum) || qtyNum < 0.001) {
      errs.quantity = 'Quantity must be greater than 0.';
    } else if (!/^\d+(\.\d{1,3})?$/.test(qtyStr)) {
      errs.quantity = 'Quantity can have at most 3 decimal places.';
    }

    if (!form.location.trim()) errs.location = 'Pickup location is required.';
    if (!form.pickupTerms.trim()) errs.pickupTerms = 'Pickup terms are required.';
    if (!form.pickupWindowStart) errs.pickupWindowStart = 'Pickup window start date and time are required.';
    if (!form.pickupWindowEnd) errs.pickupWindowEnd = 'Pickup window end date and time are required.';
    if (
      form.pickupWindowStart &&
      form.pickupWindowEnd &&
      new Date(form.pickupWindowEnd) < new Date(form.pickupWindowStart)
    ) {
      errs.validPickupWindow = 'Pickup window end must be on or after pickup window start.';
    }

    if (existingImages.length + selectedItems.length > MAX_IMAGES_PER_LISTING) {
      setPhotoError(`Maximum ${MAX_IMAGES_PER_LISTING} photos allowed per listing.`);
      errs._photo = `Remove extra photos so total does not exceed ${MAX_IMAGES_PER_LISTING}.`;
    }

    return errs;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setGeneralError('');
    setSuccessMsg('');
    setPhotoError('');
    setFieldErrors({});

    const clientErrors = validateBeforeSubmit();
    if (Object.keys(clientErrors).length > 0) {
      const { _photo, ...formFieldErrors } = clientErrors;
      setFieldErrors(formFieldErrors);
      const summary = Object.values(clientErrors).join(' ');
      setGeneralError(`Please fix the highlighted fields: ${summary}`);
      setTimeout(() => errorAlertRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 0);
      return;
    }

    setSaving(true);
    let currentListing = null;
    const hadListingBeforeSubmit = Boolean(activeListingId);

    try {
      const payload = {
        ...form,
        quantity: Number(form.quantity),
        dimensions: form.dimensions.trim() || null,
        areaCode: form.areaCode.trim() || null,
        pickupWindowStart: form.pickupWindowStart.length === 16 ? `${form.pickupWindowStart}:00` : form.pickupWindowStart,
        pickupWindowEnd: form.pickupWindowEnd.length === 16 ? `${form.pickupWindowEnd}:00` : form.pickupWindowEnd,
      };

      if (activeListingId) {
        const { data } = await api.put(`/material-listings/${activeListingId}`, payload);
        currentListing = data;
      } else {
        const { data } = await api.post('/material-listings', payload);
        currentListing = data;
        setSavedListingId(data.id);
      }
    } catch (err) {
      const data = err.response?.data;
      if (data?.fieldErrors) setFieldErrors(data.fieldErrors);
      setGeneralError(getApiErrorMessage(err, 'Unable to save material listing.'));
      setSaving(false);
      setTimeout(() => errorAlertRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 0);
      return;
    }

    if (selectedItems.length > 0) {
      try {
        const formData = new FormData();
        selectedItems.forEach((item) => formData.append('files', item.file));
        const { data: uploadedImages } = await api.post(
          `/material-listings/${currentListing.id}/images`,
          formData
        );
        setExistingImages((prev) => [...prev, ...(uploadedImages || [])]);
        selectedItems.forEach((item) => URL.revokeObjectURL(item.previewUrl));
        setSelectedItems([]);
      } catch (err) {
        const uploadMsg = getApiErrorMessage(err, 'Failed to upload photos.');
        setPhotoError(uploadMsg);
        setGeneralError(
          `Listing #${currentListing.id} was saved, but photo upload failed: ${uploadMsg} ` +
          `Fix or remove the photo below and click Retry Save & Upload (no duplicate listing will be created).`
        );
        setSaving(false);
        setTimeout(() => errorAlertRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 0);
        return;
      }
    }

    setSaving(false);
    navigate(`/listings/${currentListing.id}`, {
      state: { flash: hadListingBeforeSubmit ? 'Listing updated successfully.' : 'Listing published successfully.' },
    });
  };

  if (loading) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-success" role="status"></div>
      </div>
    );
  }

  return (
    <div className="container py-4">
      <div className="row justify-content-center">
        <div className="col-lg-9">
          <div className="d-flex justify-content-between align-items-center mb-3">
            <div>
              <h2 className="fw-bold mb-1">
                {effectiveIsEdit ? 'Edit Material Listing' : 'Post Reusable Material'}
              </h2>
              <p className="text-muted small mb-0">
                Provide accurate composition, condition grade, quantity, and pickup availability.
                Hazardous or legally controlled materials are strictly rejected.
              </p>
            </div>
            <Link to={activeListingId ? `/listings/${activeListingId}` : '/marketplace'} className="btn btn-outline-secondary btn-sm">
              Cancel
            </Link>
          </div>

          {!editable && (
            <div className="alert alert-warning" role="alert">
              <i className="bi bi-lock-fill me-2"></i>
              This listing is currently <strong>{listingStatus}</strong> or has reserved quantity and cannot be edited.
            </div>
          )}

          {generalError && (
            <div ref={errorAlertRef} className="alert alert-danger py-2 small" role="alert">
              <i className="bi bi-exclamation-triangle-fill me-2"></i>
              {generalError}
            </div>
          )}
          {successMsg && (
            <div className="alert alert-success py-2 small" role="alert">
              {successMsg}
            </div>
          )}

          <div className="card border-0 shadow-sm">
            <div className="card-body p-4">
              <form onSubmit={handleSubmit} noValidate>
                <div className="row g-3">
                  <div className="col-md-8">
                    <label className="form-label fw-semibold">Listing Title *</label>
                    <input
                      type="text"
                      name="title"
                      className={`form-control ${fieldErrors.title ? 'is-invalid' : ''}`}
                      value={form.title}
                      onChange={handleChange}
                      disabled={!editable}
                      placeholder="e.g. Clean Baltic Birch Plywood Offcuts"
                      required
                    />
                    {fieldErrors.title && <div className="invalid-feedback">{fieldErrors.title}</div>}
                  </div>

                  <div className="col-md-4">
                    <label className="form-label fw-semibold">Material Category *</label>
                    <select
                      name="category"
                      className={`form-select ${fieldErrors.category ? 'is-invalid' : ''}`}
                      value={form.category}
                      onChange={handleChange}
                      disabled={!editable}
                    >
                      {MATERIAL_CATEGORIES.map((c) => (
                        <option key={c.value} value={c.value}>{c.label}</option>
                      ))}
                    </select>
                    {fieldErrors.category && <div className="invalid-feedback">{fieldErrors.category}</div>}
                  </div>

                  <div className="col-12">
                    <label className="form-label fw-semibold">Description *</label>
                    <textarea
                      name="description"
                      rows={3}
                      className={`form-control ${fieldErrors.description ? 'is-invalid' : ''}`}
                      value={form.description}
                      onChange={handleChange}
                      disabled={!editable}
                      placeholder="Describe source, storage conditions, and reuse suitability..."
                      required
                    ></textarea>
                    {fieldErrors.description && <div className="invalid-feedback">{fieldErrors.description}</div>}
                  </div>

                  <div className="col-md-6">
                    <label className="form-label fw-semibold">Composition *</label>
                    <input
                      type="text"
                      name="composition"
                      className={`form-control ${fieldErrors.composition ? 'is-invalid' : ''}`}
                      value={form.composition}
                      onChange={handleChange}
                      disabled={!editable}
                      placeholder="e.g. 100% untreated birch multi-ply"
                      required
                    />
                    {fieldErrors.composition && <div className="invalid-feedback">{fieldErrors.composition}</div>}
                  </div>

                  <div className="col-md-6">
                    <label className="form-label fw-semibold">Dimensions / Format</label>
                    <input
                      type="text"
                      name="dimensions"
                      className={`form-control ${fieldErrors.dimensions ? 'is-invalid' : ''}`}
                      value={form.dimensions}
                      onChange={handleChange}
                      disabled={!editable}
                      placeholder="e.g. 60cm x 40cm x 18mm"
                    />
                    {fieldErrors.dimensions && <div className="invalid-feedback">{fieldErrors.dimensions}</div>}
                  </div>

                  <div className="col-md-4">
                    <label className="form-label fw-semibold">Quantity *</label>
                    <input
                      type="number"
                      step="0.001"
                      min="0.001"
                      name="quantity"
                      className={`form-control ${fieldErrors.quantity ? 'is-invalid' : ''}`}
                      value={form.quantity}
                      onChange={handleChange}
                      disabled={!editable}
                      required
                    />
                    {fieldErrors.quantity && <div className="invalid-feedback">{fieldErrors.quantity}</div>}
                  </div>

                  <div className="col-md-4">
                    <label className="form-label fw-semibold">Unit *</label>
                    <select
                      name="unit"
                      className={`form-select ${fieldErrors.unit ? 'is-invalid' : ''}`}
                      value={form.unit}
                      onChange={handleChange}
                      disabled={!editable}
                    >
                      {MATERIAL_UNITS.map((u) => (
                        <option key={u.value} value={u.value}>{u.label}</option>
                      ))}
                    </select>
                    {fieldErrors.unit && <div className="invalid-feedback">{fieldErrors.unit}</div>}
                  </div>

                  <div className="col-md-4">
                    <label className="form-label fw-semibold">Condition Grade *</label>
                    <select
                      name="conditionGrade"
                      className={`form-select ${fieldErrors.conditionGrade ? 'is-invalid' : ''}`}
                      value={form.conditionGrade}
                      onChange={handleChange}
                      disabled={!editable}
                    >
                      {CONDITION_GRADES.map((g) => (
                        <option key={g.value} value={g.value}>{g.label}</option>
                      ))}
                    </select>
                    {fieldErrors.conditionGrade && <div className="invalid-feedback">{fieldErrors.conditionGrade}</div>}
                  </div>

                  <div className="col-md-8">
                    <label className="form-label fw-semibold">Pickup Location *</label>
                    <input
                      type="text"
                      name="location"
                      className={`form-control ${fieldErrors.location ? 'is-invalid' : ''}`}
                      value={form.location}
                      onChange={handleChange}
                      disabled={!editable}
                      placeholder="e.g. North Industrial Park, Dock B"
                      required
                    />
                    {fieldErrors.location && <div className="invalid-feedback">{fieldErrors.location}</div>}
                  </div>

                  <div className="col-md-4">
                    <label className="form-label fw-semibold">Area Code</label>
                    <input
                      type="text"
                      name="areaCode"
                      className={`form-control ${fieldErrors.areaCode ? 'is-invalid' : ''}`}
                      value={form.areaCode}
                      onChange={handleChange}
                      disabled={!editable}
                      placeholder="e.g. 560001"
                    />
                    {fieldErrors.areaCode && <div className="invalid-feedback">{fieldErrors.areaCode}</div>}
                  </div>

                  <div className="col-md-6">
                    <label className="form-label fw-semibold">Pickup Window Start *</label>
                    <input
                      type="datetime-local"
                      name="pickupWindowStart"
                      className={`form-control ${fieldErrors.pickupWindowStart ? 'is-invalid' : ''}`}
                      value={form.pickupWindowStart}
                      onChange={handleChange}
                      disabled={!editable}
                      required
                    />
                    {fieldErrors.pickupWindowStart && (
                      <div className="invalid-feedback">{fieldErrors.pickupWindowStart}</div>
                    )}
                  </div>

                  <div className="col-md-6">
                    <label className="form-label fw-semibold">Pickup Window End *</label>
                    <input
                      type="datetime-local"
                      name="pickupWindowEnd"
                      className={`form-control ${fieldErrors.pickupWindowEnd || fieldErrors.validPickupWindow ? 'is-invalid' : ''}`}
                      value={form.pickupWindowEnd}
                      onChange={handleChange}
                      disabled={!editable}
                      required
                    />
                    {(fieldErrors.pickupWindowEnd || fieldErrors.validPickupWindow) && (
                      <div className="invalid-feedback">
                        {fieldErrors.pickupWindowEnd || fieldErrors.validPickupWindow}
                      </div>
                    )}
                  </div>

                  <div className="col-12">
                    <label className="form-label fw-semibold">Pickup & Handling Terms *</label>
                    <input
                      type="text"
                      name="pickupTerms"
                      className={`form-control ${fieldErrors.pickupTerms ? 'is-invalid' : ''}`}
                      value={form.pickupTerms}
                      onChange={handleChange}
                      disabled={!editable}
                      placeholder="e.g. Weekdays 09:00-17:00; forklift assistance available"
                      required
                    />
                    {fieldErrors.pickupTerms && <div className="invalid-feedback">{fieldErrors.pickupTerms}</div>}
                  </div>

                  <div className="col-12">
                    <label className="form-label fw-semibold">
                      Material Photos (JPEG / PNG / WEBP / GIF, max {MAX_IMAGE_SIZE_MB} MB each, up to {MAX_IMAGES_PER_LISTING} photos)
                    </label>
                    <input
                      type="file"
                      className={`form-control ${photoError ? 'is-invalid' : ''}`}
                      accept="image/jpeg,image/png,image/webp,image/gif,.jpg,.jpeg,.jfif,.png,.webp,.gif"
                      multiple
                      disabled={!editable || existingImages.length + selectedItems.length >= MAX_IMAGES_PER_LISTING}
                      onChange={handleFileChange}
                    />
                    {photoError && <div className="invalid-feedback d-block">{photoError}</div>}

                    {selectedItems.length > 0 && (
                      <div className="mt-3">
                        <div className="small fw-semibold text-muted mb-2">
                          Ready to upload ({selectedItems.length})
                        </div>
                        <div className="d-flex flex-wrap gap-2">
                          {selectedItems.map((item) => (
                            <div key={item.key} className="position-relative border rounded p-1 bg-white" style={{ width: '132px' }}>
                              <img
                                src={item.previewUrl}
                                alt={item.file.name}
                                className="rounded w-100"
                                style={{ height: '84px', objectFit: 'cover' }}
                              />
                              <div className="text-truncate small mt-1" title={item.file.name}>
                                {item.file.name}
                              </div>
                              <div className="text-muted" style={{ fontSize: '0.7rem' }}>
                                {formatFileSize(item.file.size)}
                              </div>
                              <button
                                type="button"
                                className="btn btn-outline-danger btn-sm w-100 mt-1 py-0"
                                onClick={() => handleRemoveSelectedItem(item.key)}
                              >
                                Remove
                              </button>
                            </div>
                          ))}
                        </div>
                      </div>
                    )}

                    {existingImages.length > 0 && (
                      <div className="mt-3">
                        <div className="small fw-semibold text-muted mb-2">
                          Uploaded photos ({existingImages.length})
                        </div>
                        <div className="d-flex flex-wrap gap-2">
                          {existingImages.map((img) => (
                            <div key={img.id} className="position-relative border rounded p-1 bg-light" style={{ width: '132px' }}>
                              <img
                                src={resolveImageUrl(img.fileUrl)}
                                alt={img.originalFilename || 'Listing'}
                                className="rounded w-100"
                                style={{ height: '84px', objectFit: 'cover' }}
                              />
                              {editable && (
                                <button
                                  type="button"
                                  className="btn btn-danger btn-sm w-100 mt-1 py-0"
                                  onClick={() => handleDeleteExistingImage(img.id)}
                                >
                                  Remove
                                </button>
                              )}
                            </div>
                          ))}
                        </div>
                      </div>
                    )}
                  </div>
                </div>

                {editable && (
                  <div className="mt-4 d-flex flex-wrap align-items-center gap-2">
                    <button type="submit" className="btn btn-success px-4" disabled={saving}>
                      {saving
                        ? 'Saving...'
                        : savedListingId && !id
                          ? 'Retry Save & Upload'
                          : effectiveIsEdit
                            ? 'Update Listing'
                            : 'Publish Listing'}
                    </button>
                    {savedListingId && !id && (
                      <Link to={`/listings/${savedListingId}`} className="btn btn-outline-secondary">
                        Continue to Saved Listing #{savedListingId}
                      </Link>
                    )}
                  </div>
                )}
              </form>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default ListingEditorPage;
