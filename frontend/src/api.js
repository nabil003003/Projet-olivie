const GATEWAY_URL = import.meta.env.VITE_GATEWAY_URL || 'http://localhost:8080';
const KEYCLOAK_TOKEN_URL =
  import.meta.env.VITE_KEYCLOAK_TOKEN_URL ||
  'http://localhost:8180/realms/olv2/protocol/openid-connect/token';

export async function loginKeycloak(username, password) {
  const body = new URLSearchParams({
    client_id: 'olv2-frontend',
    grant_type: 'password',
    username,
    password,
  });

  const res = await fetch(KEYCLOAK_TOKEN_URL, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  });

  if (!res.ok) {
    throw new Error('Identifiants invalides ou Keycloak indisponible (port 8180).');
  }
  const data = await res.json();
  const payload = JSON.parse(atob(data.access_token.split('.')[1]));
  return {
    token: data.access_token,
    username: payload.preferred_username || username,
    roles: payload.realm_access?.roles || [],
  };
}

async function apiFetch(path, token, options = {}) {
  const headers = {
    ...(options.headers || {}),
    Authorization: `Bearer ${token}`,
  };
  const res = await fetch(`${GATEWAY_URL}${path}`, { ...options, headers });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) {
    throw new Error(data?.detail || data?.title || `Erreur HTTP ${res.status}`);
  }
  return data;
}

export function uploadPlantImage(token, { file, parcelleId, variete, organe, surfaceM2 }) {
  const form = new FormData();
  form.append('file', file);
  form.append('parcelleId', parcelleId);
  form.append('variete', variete);
  form.append('organe', organe);
  form.append('surfaceM2', String(surfaceM2));
  return apiFetch('/api/plant-images', token, { method: 'POST', body: form });
}

export function createDiagnosis(token, imageId) {
  return apiFetch('/api/disease-diagnoses', token, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ imageId }),
  });
}

export function listPlantImages(token) {
  return apiFetch('/api/plant-images', token);
}

export async function fetchImageBlobUrl(token, imageId) {
  const res = await fetch(`${GATEWAY_URL}/api/plant-images/${imageId}/content`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!res.ok) {
    throw new Error(`Image indisponible (HTTP ${res.status})`);
  }
  const blob = await res.blob();
  return URL.createObjectURL(blob);
}

export function listDiagnoses(token) {
  return apiFetch('/api/disease-diagnoses', token);
}

export function listReviews(token) {
  return apiFetch('/api/agronomist-reviews', token);
}

export function submitReviewDecision(token, diagnosisId, payload) {
  return apiFetch(`/api/agronomist-reviews/${diagnosisId}/decision`, token, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
}

export function listAlerts(token) {
  return apiFetch('/api/alerts', token);
}

export function acknowledgeAlert(token, alertId) {
  return apiFetch(`/api/alerts/${alertId}/acknowledge`, token, { method: 'PATCH' });
}
