import React, { useEffect, useState } from 'react';
import {
  acknowledgeAlert,
  createDiagnosis,
  listAlerts,
  listDiagnoses,
  listReviews,
  loginKeycloak,
  submitReviewDecision,
  uploadPlantImage,
} from './api';

const CLASS_LABELS = {
  Healthy: 'Feuille saine (Healthy)',
  aculus_olearius: 'Acariose (aculus_olearius)',
  olive_peacock_spot: 'Œil de paon (olive_peacock_spot)',
};

export default function App() {
  const [auth, setAuth] = useState(null);
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('admin');
  const [tab, setTab] = useState('upload');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  // Upload & Diagnostic state
  const [file, setFile] = useState(null);
  const [previewUrl, setPreviewUrl] = useState('');
  const [parcelleId, setParcelleId] = useState('PARCELLE-MARRAKECH-01');
  const [variete, setVariete] = useState('Picholine Marocaine');
  const [organe, setOrgane] = useState('FEUILLE');
  const [surfaceM2, setSurfaceM2] = useState(250);
  const [lastImage, setLastImage] = useState(null);
  const [lastDiagnosis, setLastDiagnosis] = useState(null);

  // Lists
  const [diagnoses, setDiagnoses] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [alerts, setAlerts] = useState([]);

  // Review form state per diagnosisId
  const [reviewForm, setReviewForm] = useState({});

  const isAgronome = auth?.roles?.includes('AGRONOME') || auth?.roles?.includes('ADMIN');

  async function refreshAll(token) {
    try {
      const [d, r, a] = await Promise.all([
        listDiagnoses(token),
        listReviews(token),
        listAlerts(token),
      ]);
      setDiagnoses(d || []);
      setReviews(r || []);
      setAlerts(a || []);
    } catch (e) {
      setError(e.message);
    }
  }

  useEffect(() => {
    if (auth?.token) {
      refreshAll(auth.token);
    }
  }, [auth, tab]);

  async function handleLogin(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const session = await loginKeycloak(username, password);
      setAuth(session);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function handleUploadAndDiagnose(e) {
    e.preventDefault();
    if (!file) {
      setError('Veuillez sélectionner une image de feuille d’olivier.');
      return;
    }
    setError('');
    setBusy(true);
    setLastImage(null);
    setLastDiagnosis(null);
    try {
      const uploaded = await uploadPlantImage(auth.token, {
        file,
        parcelleId,
        variete,
        organe,
        surfaceM2,
      });
      setLastImage(uploaded);

      if (!uploaded.imageInexploitable) {
        const diag = await createDiagnosis(auth.token, uploaded.imageId);
        setLastDiagnosis(diag);
        await refreshAll(auth.token);
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function handleDecision(diagnosisId, decision) {
    setError('');
    setBusy(true);
    const form = reviewForm[diagnosisId] || {};
    try {
      await submitReviewDecision(auth.token, diagnosisId, {
        decision,
        finalClass: decision === 'CORRIGE' ? form.finalClass || 'olive_peacock_spot' : null,
        gravite: Number(form.gravite || 3),
        commentaire: form.commentaire || '',
      });
      await refreshAll(auth.token);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function handleAcknowledge(alertId) {
    setError('');
    try {
      await acknowledgeAlert(auth.token, alertId);
      await refreshAll(auth.token);
    } catch (err) {
      setError(err.message);
    }
  }

  if (!auth) {
    return (
      <div className="login-shell">
        <div className="card login-card">
          <h1>OLV-2</h1>
          <p className="subtitle">Diagnostic précoce des maladies de l'olivier — Microservices & ViT-Tiny</p>
          {error && <div className="alert-error">{error}</div>}
          <form onSubmit={handleLogin} className="stack">
            <label>
              Utilisateur Keycloak
              <input value={username} onChange={(e) => setUsername(e.target.value)} required />
            </label>
            <label>
              Mot de passe
              <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
            </label>
            <button type="submit" className="btn-primary" disabled={busy}>
              {busy ? 'Connexion...' : 'Se connecter via Keycloak'}
            </button>
          </form>
          <div className="demo-accounts">
            <span>Comptes démo :</span>
            <button type="button" onClick={() => { setUsername('agriculteur'); setPassword('agriculteur'); }}>
              agriculteur
            </button>
            <button type="button" onClick={() => { setUsername('agronome'); setPassword('agronome'); }}>
              agronome
            </button>
            <button type="button" onClick={() => { setUsername('admin'); setPassword('admin'); }}>
              admin
            </button>
          </div>
        </div>
      </div>
    );
  }

  const pendingCount = reviews.filter((r) => r.reviewStatus === 'EN_ATTENTE').length;
  const openAlertsCount = alerts.filter((a) => a.alertStatus === 'OUVERTE').length;

  return (
    <div className="app-shell">
      <header className="topbar">
        <div>
          <strong>OLV-2</strong> — Plateforme Phytosanitaire Olivier (ViT-Tiny)
        </div>
        <div className="user-pill">
          <span>
            {auth.username} ({auth.roles.filter((r) => ['AGRICULTEUR', 'AGRONOME', 'ADMIN'].includes(r)).join(', ')})
          </span>
          <button className="btn-secondary" onClick={() => setAuth(null)}>Déconnexion</button>
        </div>
      </header>

      <nav className="tabs">
        <button className={tab === 'upload' ? 'active' : ''} onClick={() => setTab('upload')}>
          1. Upload & Diagnostic IA
        </button>
        <button className={tab === 'reviews' ? 'active' : ''} onClick={() => setTab('reviews')}>
          2. Validation Agronome ({pendingCount})
        </button>
        <button className={tab === 'alerts' ? 'active' : ''} onClick={() => setTab('alerts')}>
          3. Alertes Phytosanitaires ({openAlertsCount})
        </button>
      </nav>

      <main className="container">
        {error && <div className="alert-error">{error}</div>}

        {tab === 'upload' && (
          <div className="grid-2">
            <section className="card">
              <h2>Soumettre une photo d'olivier</h2>
              <form onSubmit={handleUploadAndDiagnose} className="stack">
                <label>
                  Image (JPEG / PNG)
                  <input
                    type="file"
                    accept="image/jpeg,image/png"
                    onChange={(e) => {
                      const f = e.target.files?.[0] || null;
                      setFile(f);
                      setPreviewUrl(f ? URL.createObjectURL(f) : '');
                    }}
                  />
                </label>
                {previewUrl && <img src={previewUrl} alt="Aperçu" className="preview-img" />}
                <label>
                  Parcelle
                  <input value={parcelleId} onChange={(e) => setParcelleId(e.target.value)} required />
                </label>
                <div className="row-2">
                  <label>
                    Variété
                    <input value={variete} onChange={(e) => setVariete(e.target.value)} required />
                  </label>
                  <label>
                    Organe
                    <select value={organe} onChange={(e) => setOrgane(e.target.value)}>
                      <option value="FEUILLE">FEUILLE</option>
                      <option value="FRUIT">FRUIT</option>
                      <option value="ARBRE">ARBRE</option>
                    </select>
                  </label>
                </div>
                <label>
                  Surface concernée (m²)
                  <input
                    type="number"
                    min="1"
                    value={surfaceM2}
                    onChange={(e) => setSurfaceM2(Number(e.target.value))}
                    required
                  />
                </label>
                <button type="submit" className="btn-primary" disabled={busy}>
                  {busy ? 'Analyse en cours...' : 'Analyser la photo (Qualité + ViT-Tiny)'}
                </button>
              </form>
            </section>

            <section className="card">
              <h2>Résultat du pipeline IA</h2>
              {!lastImage && <p className="muted">Soumettez une image pour lancer le contrôle qualité et l'inférence ViT-Tiny.</p>}

              {lastImage && (
                <div className="result-box">
                  <h3>Étape 1 — Contrôle qualité (plant-image-service)</h3>
                  <p>
                    Résolution : <strong>{lastImage.width}×{lastImage.height}</strong> | Netteté :{' '}
                    <strong>{lastImage.blurScore}</strong> | Luminosité : <strong>{lastImage.brightnessScore}</strong> |
                    Score : <strong>{lastImage.qualityScore}/100</strong>
                  </p>
                  <span className={`badge ${lastImage.imageInexploitable ? 'badge-red' : 'badge-green'}`}>
                    {lastImage.imageInexploitable ? 'INEXPLOITABLE (bloquée avant IA)' : 'IMAGE VALIDE'}
                  </span>
                  {lastImage.rejectionReason && <p className="text-danger">{lastImage.rejectionReason}</p>}
                </div>
              )}

              {lastDiagnosis && (
                <div className="result-box">
                  <h3>Étape 2 — Inférence ViT-Tiny calibrée (T = {lastDiagnosis.temperature})</h3>
                  <p>
                    Classe prédite : <strong>{CLASS_LABELS[lastDiagnosis.predictedClass] || lastDiagnosis.predictedClass}</strong>
                  </p>
                  <p>
                    Confiance calibrée : <strong>{(lastDiagnosis.confidence * 100).toFixed(2)} %</strong>{' '}
                    <span className={`badge ${lastDiagnosis.status === 'AUTOMATIQUE' ? 'badge-green' : 'badge-amber'}`}>
                      {lastDiagnosis.status} (seuil {(lastDiagnosis.abstentionThreshold * 100).toFixed(0)}%)
                    </span>
                  </p>
                  <div className="prob-list">
                    {Object.entries(lastDiagnosis.probabilities || {}).map(([cls, p]) => (
                      <div key={cls} className="prob-row">
                        <span>{CLASS_LABELS[cls] || cls}</span>
                        <div className="bar-bg">
                          <div className="bar-fill" style={{ width: `${Math.round(p * 100)}%` }} />
                        </div>
                        <span>{(p * 100).toFixed(1)}%</span>
                      </div>
                    ))}
                  </div>
                  <p className="muted small">
                    Modèle : {lastDiagnosis.modelVersion} | Poids : {lastDiagnosis.weightsStatus} | Temps : {lastDiagnosis.inferenceTimeMs} ms
                  </p>
                  <p className="info-note">
                    Événement <code>DiagnosticDisponible</code> publié sur RabbitMQ → en attente de validation agronome.
                  </p>
                </div>
              )}
            </section>
          </div>
        )}

        {tab === 'reviews' && (
          <section className="card">
            <div className="section-head">
              <h2>File de validation agronome (agronomist-review-service)</h2>
              <button className="btn-secondary" onClick={() => refreshAll(auth.token)}>Rafraîchir</button>
            </div>
            {reviews.length === 0 ? (
              <p className="muted">Aucun diagnostic en file.</p>
            ) : (
              <div className="stack">
                {reviews.map((r) => {
                  const f = reviewForm[r.diagnosisId] || { gravite: 3, finalClass: r.aiPredictedClass, commentaire: '' };
                  return (
                    <div key={r.id} className="item-card">
                      <div className="item-top">
                        <div>
                          <strong>{r.parcelleId}</strong> ({r.variete}, {r.surfaceM2} m²) — IA :{' '}
                          <strong>{CLASS_LABELS[r.aiPredictedClass] || r.aiPredictedClass}</strong> ({(r.aiConfidence * 100).toFixed(1)}%)
                        </div>
                        <span className={`badge ${r.reviewStatus === 'EN_ATTENTE' ? 'badge-amber' : 'badge-green'}`}>
                          {r.reviewStatus}
                        </span>
                      </div>
                      <p className="muted small">
                        Statut IA : {r.aiStatus} | Modèle : {r.modelVersion}
                        {r.reviewedBy ? ` | Validé par ${r.reviewedBy} -> ${r.finalClass || 'Rejeté'}` : ''}
                      </p>

                      {r.reviewStatus === 'EN_ATTENTE' && isAgronome && (
                        <div className="review-actions">
                          <select
                            value={f.finalClass}
                            onChange={(e) =>
                              setReviewForm({ ...reviewForm, [r.diagnosisId]: { ...f, finalClass: e.target.value } })
                            }
                          >
                            <option value="olive_peacock_spot">Œil de paon (olive_peacock_spot)</option>
                            <option value="aculus_olearius">Acariose (aculus_olearius)</option>
                            <option value="Healthy">Feuille saine (Healthy)</option>
                          </select>
                          <select
                            value={f.gravite}
                            onChange={(e) =>
                              setReviewForm({ ...reviewForm, [r.diagnosisId]: { ...f, gravite: Number(e.target.value) } })
                            }
                          >
                            {[1, 2, 3, 4, 5].map((g) => (
                              <option key={g} value={g}>Gravité {g}/5</option>
                            ))}
                          </select>
                          <input
                            placeholder="Commentaire agronomique..."
                            value={f.commentaire}
                            onChange={(e) =>
                              setReviewForm({ ...reviewForm, [r.diagnosisId]: { ...f, commentaire: e.target.value } })
                            }
                          />
                          <button className="btn-primary" onClick={() => handleDecision(r.diagnosisId, 'CONFIRME')}>
                            Confirmer
                          </button>
                          <button className="btn-secondary" onClick={() => handleDecision(r.diagnosisId, 'CORRIGE')}>
                            Corriger
                          </button>
                          <button className="btn-danger" onClick={() => handleDecision(r.diagnosisId, 'REJETE')}>
                            Rejeter
                          </button>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        )}

        {tab === 'alerts' && (
          <section className="card">
            <div className="section-head">
              <h2>Alertes phytosanitaires (plant-health-alert-service)</h2>
              <button className="btn-secondary" onClick={() => refreshAll(auth.token)}>Rafraîchir</button>
            </div>
            <p className="muted small">
              Créées uniquement après confirmation humaine d'une maladie. Priorité = gravité × surface(m²) × confiance.
            </p>
            {alerts.length === 0 ? (
              <p className="muted">Aucune alerte active.</p>
            ) : (
              <div className="stack">
                {alerts.map((a) => (
                  <div key={a.id} className="item-card">
                    <div className="item-top">
                      <div>
                        <strong>{a.parcelleId}</strong> — {CLASS_LABELS[a.diseaseClass] || a.diseaseClass}
                      </div>
                      <div>
                        <span
                          className={`badge ${
                            a.priorityLevel === 'CRITIQUE'
                              ? 'badge-red'
                              : a.priorityLevel === 'MOYENNE'
                              ? 'badge-amber'
                              : 'badge-green'
                          }`}
                        >
                          {a.priorityLevel} (score {a.priorityScore})
                        </span>
                      </div>
                    </div>
                    <p>{a.recommendation}</p>
                    <p className="muted small">
                      Gravité {a.gravite}/5 × {a.surfaceM2} m² × {(a.confidence * 100).toFixed(1)}% | Validé par {a.validatedBy} | Notification : {a.notificationStatus}
                    </p>
                    {a.alertStatus === 'OUVERTE' ? (
                      <button className="btn-primary" onClick={() => handleAcknowledge(a.id)}>
                        Marquer comme prise en charge
                      </button>
                    ) : (
                      <span className="badge badge-green">PRISE EN CHARGE</span>
                    )}
                  </div>
                ))}
              </div>
            )}
          </section>
        )}
      </main>
    </div>
  );
}
