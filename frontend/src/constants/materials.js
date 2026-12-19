export const MATERIAL_CATEGORIES = [
  { value: 'WOOD', label: 'Wood & Timber' },
  { value: 'METAL', label: 'Metal & Truss' },
  { value: 'PACKAGING', label: 'Packaging & Cartons' },
  { value: 'TEXTILES', label: 'Textiles & Canvas' },
  { value: 'PLASTICS', label: 'Reusable Plastics' },
  { value: 'FIXTURES', label: 'Fixtures & Shelving' },
  { value: 'EVENT_SUPPLIES', label: 'Event Supplies' },
  { value: 'PAPER_CARDBOARD', label: 'Paper & Cardboard' },
  { value: 'GLASS', label: 'Glass Panels & Jars' },
  { value: 'OTHER', label: 'Other Reusable Material' },
];

export const CONDITION_GRADES = [
  { value: 'LIKE_NEW', label: 'Like New', badge: 'bg-success' },
  { value: 'GOOD', label: 'Good', badge: 'bg-primary' },
  { value: 'FAIR', label: 'Fair', badge: 'bg-warning text-dark' },
  { value: 'SALVAGE_REUSABLE', label: 'Salvage Reusable', badge: 'bg-secondary' },
];

export const MATERIAL_UNITS = [
  { value: 'KG', label: 'Kilograms (kg)' },
  { value: 'UNITS', label: 'Units / Pieces' },
  { value: 'METERS', label: 'Meters (m)' },
  { value: 'SQ_METERS', label: 'Square Meters (m²)' },
  { value: 'LITERS_NON_HAZ', label: 'Liters (Non-Hazardous)' },
  { value: 'PALLETS', label: 'Pallets' },
  { value: 'BOXES', label: 'Boxes' },
];

export function getConditionBadge(grade) {
  return CONDITION_GRADES.find((g) => g.value === grade)?.badge || 'bg-secondary';
}

export function formatCondition(grade) {
  return CONDITION_GRADES.find((g) => g.value === grade)?.label || grade;
}

export function formatCategory(cat) {
  return MATERIAL_CATEGORIES.find((c) => c.value === cat)?.label || cat;
}

export function formatRole(role) {
  if (role === 'ORGANIZATION') return 'Organization';
  if (role === 'VERIFIER') return 'Verifier';
  return role || '';
}

export function formatDateTime(dt) {
  if (!dt) return '—';
  const parsed = new Date(dt);
  if (Number.isNaN(parsed.getTime())) return dt;
  return parsed.toLocaleString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function resolveImageUrl(fileUrl) {
  if (!fileUrl) return '';
  if (fileUrl.startsWith('http://') || fileUrl.startsWith('https://')) {
    return fileUrl;
  }
  const apiBase = import.meta.env.VITE_API_BASE_URL || '/api';
  if (apiBase.startsWith('http') && fileUrl.startsWith('/')) {
    try {
      const origin = new URL(apiBase).origin;
      return origin + fileUrl;
    } catch {
      return fileUrl;
    }
  }
  return fileUrl;
}
