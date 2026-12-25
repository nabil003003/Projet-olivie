import React, { useEffect, useMemo, useState } from 'react';
import {
  acknowledgeAlert,
  createDiagnosis,
  fetchImageBlobUrl,
  listAlerts,
  listDiagnoses,
  listPlantImages,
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

const ROLE_META = {
  AGRICULTEUR: { label: 'Agriculteur', space: 'Espace Exploitations', badge: 'badge-olive' },
  AGRONOME: { label: 'Agronome', space: 'Console de Validation Experte', badge: 'badge-blue' },
  ADMIN: { label: 'Administrateur', space: 'Tableau de Bord Supervision', badge: 'badge-dark' },
};

function resolvePrimaryRole(roles = []) {
  if (roles.includes('ADMIN')) return 'ADMIN';
  if (roles.includes('AGRONOME')) return 'AGRONOME';
  return 'AGRICULTEUR';
}

function formatDate(value) {
  if (!value) return '—';
  try {
    return new Date(value).toLocaleString('fr-FR', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });
  } catch {
    return String(value);
  }
}

function SecureThumbnail({ token, imageId, alt }) {
  const [url, setUrl] = useState('');
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    let objectUrl = '';
    setUrl('');
    setFailed(false);
    if (!token || !imageId) return undefined;

    fetchImageBlobUrl(token, imageId)
      .then((u) => {
        objectUrl = u;
        if (active) setUrl(u);
      })
      .catch(() => {
        if (active) setFailed(true);
      });

    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [token, imageId]);

  if (failed) return <div className="thumb-fallback">Image indisponible</div>;
  if (!url) return <div className="thumb-fallback">Chargement...</div>;
  return <img src={url} alt={alt} className="review-thumb" />;
}

function DiagnosisResultCard({ image, diagnosis }) {
  if (!image && !diagnosis) {
    return (
      <div className="empty-state">
        <p className="muted">Soumettez une image pour lancer le contrôle qualité et l'inférence ViT-Tiny.</p>
      </div>
    );
  }

  return (
    <>
      {image && (
        <div className="result-box">
          <h3>Étape 1 — Contrôle qualité (Service Images)</h3>
          <p>
            Résolution : <strong>{image.width}×{image.height}</strong> | Netteté :{' '}
            <strong>{image.blurScore}</strong> | Luminosité : <strong>{image.brightnessScore}</strong> |
            Score : <strong>{image.qualityScore}/100</strong>
          </p>
          <span className={`badge ${image.imageInexploitable ? 'badge-red' : 'badge-green'}`}>
            {image.imageInexploitable ? 'INEXPLOITABLE (bloquée avant IA)' : 'IMAGE VALIDE'}
          </span>
          {image.rejectionReason && <p className="text-danger">{image.rejectionReason}</p>}
        </div>
      )}

      {diagnosis && (
        <div className="result-box">
          <h3>Étape 2 — Inférence ViT-Tiny calibrée (T = {diagnosis.temperature})</h3>
          <p>
            Classe prédite :{' '}
            <strong>{CLASS_LABELS[diagnosis.predictedClass] || diagnosis.predictedClass}</strong>
          </p>
          <p>
            Confiance calibrée : <strong>{(diagnosis.confidence * 100).toFixed(2)} %</strong>{' '}
            <span className={`badge ${diagnosis.status === 'AUTOMATIQUE' ? 'badge-green' : 'badge-amber'}`}>
              {diagnosis.status} (seuil {(diagnosis.abstentionThreshold * 100).toFixed(0)}%)
            </span>
          </p>
          <div className="prob-list">
            {Object.entries(diagnosis.probabilities || {}).map(([cls, p]) => (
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
            Modèle : {diagnosis.modelVersion} | Poids : {diagnosis.weightsStatus} | Temps : {diagnosis.inferenceTimeMs} ms
          </p>
          <p className="info-note">
            Événement <code>DiagnosticDisponible</code> publié sur RabbitMQ → en attente de validation agronome.
          </p>
        </div>
      )}
    </>
  );
}

function AlertsList({ alerts, onAcknowledge, title, subtitle }) {
  return (
    <section className="card">
      <div className="section-head">
        <div>
          <h2>{title}</h2>
          {subtitle && <p className="muted small no-margin">{subtitle}</p>}
        </div>
      </div>
      {alerts.length === 0 ? (
        <p className="muted">Aucune alerte enregistrée.</p>
      ) : (
        <div className="stack">
          {alerts.map((a) => (
            <div key={a.id} className="item-card">
              <div className="item-top">
                <div>
                  <strong>{a.parcelleId}</strong> — {CLASS_LABELS[a.diseaseClass] || a.diseaseClass}
                </div>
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
              <p>{a.recommendation}</p>
              <p className="muted small">
                Gravité {a.gravite}/5 × {a.surfaceM2} m² × {(a.confidence * 100).toFixed(1)}% | Validé par{' '}
                {a.validatedBy} | Notification : {a.notificationStatus}
              </p>
              {a.alertStatus === 'OUVERTE' ? (
                <button className="btn-primary" onClick={() => onAcknowledge(a.id)}>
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
  );
}

/* ===========================
   1. INTERFACE AGRICULTEUR
   =========================== */
function AgriculteurDashboard({ auth, images, diagnoses, alerts, onRefresh, onError }) {
  const [tab, setTab] = useState('submit');
  const [busy, setBusy] = useState(false);
  const [file, setFile] = useState(null);
  const [previewUrl, setPreviewUrl] = useState('');
  const [parcelleId, setParcelleId] = useState('PARCELLE-MARRAKECH-01');
  const [variete, setVariete] = useState('Picholine Marocaine');
  const [organe, setOrgane] = useState('FEUILLE');
  const [surfaceM2, setSurfaceM2] = useState(250);
  const [lastImage, setLastImage] = useState(null);
  const [lastDiagnosis, setLastDiagnosis] = useState(null);

  const myImages = useMemo(
    () => images.filter((i) => i.uploadedBy === auth.username),
    [images, auth.username]
  );
  const myDiagnoses = useMemo(
    () => diagnoses.filter((d) => d.requestedBy === auth.username),
    [diagnoses, auth.username]
  );
  const myParcelleIds = useMemo(() => new Set(myImages.map((i) => i.parcelleId)), [myImages]);
  const myAlerts = useMemo(
    () => alerts.filter((a) => myParcelleIds.size === 0 || myParcelleIds.has(a.parcelleId)),
    [alerts, myParcelleIds]
  );
  const openAlerts = myAlerts.filter((a) => a.alertStatus === 'OUVERTE').length;

  async function handleUploadAndDiagnose(e) {
    e.preventDefault();
    if (!file) {
      onError('Veuillez sélectionner une image de feuille d’olivier.');
      return;
    }
    onError('');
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
      }
      await onRefresh();
    } catch (err) {
      onError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function handleAcknowledge(alertId) {
    try {
      await acknowledgeAlert(auth.token, alertId);
      await onRefresh();
    } catch (err) {
      onError(err.message);
    }
  }

  return (
    <>
      <div className="kpi-grid">
        <div className="kpi-card">
          <span className="kpi-label">Mes photos soumises</span>
          <strong className="kpi-value">{myImages.length}</strong>
        </div>
        <div className="kpi-card">
          <span className="kpi-label">Images rejetées (qualité)</span>
          <strong className="kpi-value">{myImages.filter((i) => i.imageInexploitable).length}</strong>
        </div>
        <div className="kpi-card">
          <span className="kpi-label">Mes diagnostics IA</span>
          <strong className="kpi-value">{myDiagnoses.length}</strong>
        </div>
        <div className="kpi-card kpi-warn">
          <span className="kpi-label">Alertes ouvertes</span>
          <strong className="kpi-value">{openAlerts}</strong>
        </div>
      </div>

      <nav className="subtabs">
        <button className={tab === 'submit' ? 'active' : ''} onClick={() => setTab('submit')}>
          Soumettre une photo
        </button>
        <button className={tab === 'history' ? 'active' : ''} onClick={() => setTab('history')}>
          Mes diagnostics ({myDiagnoses.length})
        </button>
        <button className={tab === 'alerts' ? 'active' : ''} onClick={() => setTab('alerts')}>
          Mes alertes ({openAlerts})
        </button>
      </nav>

      {tab === 'submit' && (
        <div className="grid-2">
          <section className="card">
            <h2>Nouvelle analyse de parcelle</h2>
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
                Identifiant parcelle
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
            <h2>Résultat instantané</h2>
            <DiagnosisResultCard image={lastImage} diagnosis={lastDiagnosis} />
          </section>
        </div>
      )}

      {tab === 'history' && (
        <section className="card">
          <div className="section-head">
            <h2>Historique de mes diagnostics</h2>
            <button className="btn-secondary" onClick={onRefresh}>Rafraîchir</button>
          </div>
          {myDiagnoses.length === 0 ? (
            <p className="muted">Vous n'avez encore soumis aucun diagnostic.</p>
          ) : (
            <div className="stack">
              {myDiagnoses.map((d) => (
                <div key={d.diagnosisId} className="item-card item-with-thumb">
                  <SecureThumbnail token={auth.token} imageId={d.imageId} alt={d.parcelleId} />
                  <div className="item-body">
                    <div className="item-top">
                      <strong>{d.parcelleId} — {CLASS_LABELS[d.predictedClass] || d.predictedClass}</strong>
                      <span className={`badge ${d.status === 'AUTOMATIQUE' ? 'badge-green' : 'badge-amber'}`}>
                        {d.status} · {(d.confidence * 100).toFixed(1)}%
                      </span>
                    </div>
                    <p className="muted small">
                      Variété : {d.variete} | Surface : {d.surfaceM2} m² | Soumis le {formatDate(d.createdAt)}
                    </p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>
      )}

      {tab === 'alerts' && (
        <AlertsList
          alerts={myAlerts}
          onAcknowledge={handleAcknowledge}
          title="Alertes confirmées sur mes parcelles"
          subtitle="Ces alertes ont été validées par un agronome avant diffusion."
        />
      )}
    </>
  );
}

/* ===========================
   2. INTERFACE AGRONOME
   =========================== */
function AgronomeDashboard({ auth, reviews, alerts, onRefresh, onError }) {
  const [filter, setFilter] = useState('EN_ATTENTE');
  const [reviewForm, setReviewForm] = useState({});
  const [busyId, setBusyId] = useState('');

  const pending = reviews.filter((r) => r.reviewStatus === 'EN_ATTENTE');
  const abstentions = pending.filter((r) => r.aiStatus === 'ABSTENTION');
  const completed = reviews.filter((r) => r.reviewStatus !== 'EN_ATTENTE');

  // Priorité aux cas d'abstention dans la file d'attente
  const displayedReviews = useMemo(() => {
    const base =
      filter === 'EN_ATTENTE'
        ? pending
        : filter === 'ABSTENTION'
        ? abstentions
        : filter === 'HISTORIQUE'
        ? completed
        : reviews;
    return [...base].sort((a, b) => {
      if (a.aiStatus === 'ABSTENTION' && b.aiStatus !== 'ABSTENTION') return -1;
      if (a.aiStatus !== 'ABSTENTION' && b.aiStatus === 'ABSTENTION') return 1;
      return 0;
    });
  }, [filter, reviews, pending, abstentions, completed]);

  async function handleDecision(diagnosisId, decision) {
    onError('');
    setBusyId(diagnosisId);
    const form = reviewForm[diagnosisId] || {};
    try {
      await submitReviewDecision(auth.token, diagnosisId, {
        decision,
        finalClass: decision === 'CORRIGE' ? form.finalClass || 'olive_peacock_spot' : null,
        gravite: Number(form.gravite || 3),
        commentaire: form.commentaire || '',
      });
      await onRefresh();
    } catch (err) {
      onError(err.message);
    } finally {
      setBusyId('');
    }
  }

  async function handleAcknowledge(alertId) {
    try {
      await acknowledgeAlert(auth.token, alertId);
      await onRefresh();
    } catch (err) {
      onError(err.message);
    }
  }

  return (
    <>
      <div className="kpi-grid">
        <div className="kpi-card kpi-warn">
          <span className="kpi-label">En attente de validation</span>
          <strong className="kpi-value">{pending.length}</strong>
        </div>
        <div className="kpi-card kpi-danger">
          <span className="kpi-label">Cas prioritaires (ABSTENTION)</span>
          <strong className="kpi-value">{abstentions.length}</strong>
        </div>
        <div className="kpi-card kpi-ok">
          <span className="kpi-label">Validations traitées</span>
          <strong className="kpi-value">{completed.length}</strong>
        </div>
        <div className="kpi-card">
          <span className="kpi-label">Alertes générées</span>
          <strong className="kpi-value">{alerts.length}</strong>
        </div>
      </div>

      <nav className="subtabs">
        <button className={filter === 'EN_ATTENTE' ? 'active' : ''} onClick={() => setFilter('EN_ATTENTE')}>
          File d'attente ({pending.length})
        </button>
        <button className={filter === 'ABSTENTION' ? 'active' : ''} onClick={() => setFilter('ABSTENTION')}>
          Abstentions IA ({abstentions.length})
        </button>
        <button className={filter === 'HISTORIQUE' ? 'active' : ''} onClick={() => setFilter('HISTORIQUE')}>
          Historique ({completed.length})
        </button>
        <button className={filter === 'ALERTES' ? 'active' : ''} onClick={() => setFilter('ALERTES')}>
          Alertes ({alerts.length})
        </button>
      </nav>

      {filter === 'ALERTES' ? (
        <AlertsList
          alerts={alerts}
          onAcknowledge={handleAcknowledge}
          title="Suivi des alertes phytosanitaires"
          subtitle="Alertes créées suite aux validations expertes."
        />
      ) : (
        <section className="card">
          <div className="section-head">
            <div>
              <h2>File de validation experte</h2>
              <p className="muted small no-margin">
                Les diagnostics marqués <strong>ABSTENTION</strong> apparaissent automatiquement en priorité.
              </p>
            </div>
            <button className="btn-secondary" onClick={onRefresh}>Rafraîchir</button>
          </div>

          {displayedReviews.length === 0 ? (
            <p className="muted">Aucun dossier dans cette file.</p>
          ) : (
            <div className="stack">
              {displayedReviews.map((r) => {
                const f = reviewForm[r.diagnosisId] || {
                  gravite: 3,
                  finalClass: r.aiPredictedClass,
                  commentaire: '',
                };
                return (
                  <div
                    key={r.id}
                    className={`item-card item-with-thumb ${
                      r.reviewStatus === 'EN_ATTENTE' && r.aiStatus === 'ABSTENTION' ? 'card-priority' : ''
                    }`}
                  >
                    <SecureThumbnail token={auth.token} imageId={r.imageId} alt={r.parcelleId} />
                    <div className="item-body">
                      <div className="item-top">
                        <div>
                          <strong>{r.parcelleId}</strong> ({r.variete}, {r.surfaceM2} m²) — IA :{' '}
                          <strong>{CLASS_LABELS[r.aiPredictedClass] || r.aiPredictedClass}</strong>{' '}
                          ({(r.aiConfidence * 100).toFixed(1)}%)
                        </div>
                        <div className="badge-group">
                          {r.aiStatus === 'ABSTENTION' && (
                            <span className="badge badge-red">ABSTENTION PRIORITAIRE</span>
                          )}
                          <span className={`badge ${r.reviewStatus === 'EN_ATTENTE' ? 'badge-amber' : 'badge-green'}`}>
                            {r.reviewStatus}
                          </span>
                        </div>
                      </div>
                      <p className="muted small">
                        Modèle : {r.modelVersion} | Reçu le {formatDate(r.createdAt)}
                        {r.reviewedBy
                          ? ` | Décision par ${r.reviewedBy} → ${r.finalClass || 'Rejeté'} (gravité ${r.gravite || '—'}/5)`
                          : ''}
                      </p>
                      {r.commentaire && <p className="small"><em>« {r.commentaire} »</em></p>}

                      {r.reviewStatus === 'EN_ATTENTE' && (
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
                          <button
                            className="btn-primary"
                            disabled={busyId === r.diagnosisId}
                            onClick={() => handleDecision(r.diagnosisId, 'CONFIRME')}
                          >
                            Confirmer
                          </button>
                          <button
                            className="btn-secondary"
                            disabled={busyId === r.diagnosisId}
                            onClick={() => handleDecision(r.diagnosisId, 'CORRIGE')}
                          >
                            Corriger
                          </button>
                          <button
                            className="btn-danger"
                            disabled={busyId === r.diagnosisId}
                            onClick={() => handleDecision(r.diagnosisId, 'REJETE')}
                          >
                            Rejeter
                          </button>
                        </div>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </section>
      )}
    </>
  );
}

/* ===========================
   3. INTERFACE ADMINISTRATEUR
   =========================== */
function AdminDashboard({ auth, images, diagnoses, reviews, alerts, onRefresh, onError }) {
  const [section, setSection] = useState('overview');

  const invalidImages = images.filter((i) => i.imageInexploitable).length;
  const abstentionCount = diagnoses.filter((d) => d.status === 'ABSTENTION').length;
  const abstentionRate = diagnoses.length > 0 ? ((abstentionCount / diagnoses.length) * 100).toFixed(1) : '0.0';
  const pendingReviews = reviews.filter((r) => r.reviewStatus === 'EN_ATTENTE').length;
  const openAlerts = alerts.filter((a) => a.alertStatus === 'OUVERTE').length;
  const criticalAlerts = alerts.filter((a) => a.priorityLevel === 'CRITIQUE' && a.alertStatus === 'OUVERTE').length;

  const classDistribution = useMemo(() => {
    const counts = {};
    diagnoses.forEach((d) => {
      counts[d.predictedClass] = (counts[d.predictedClass] || 0) + 1;
    });
    return counts;
  }, [diagnoses]);

  const infraLinks = [
    { name: 'Annuaire Eureka', port: '8761', url: 'http://localhost:8761', role: 'Découverte des services' },
    { name: 'Passerelle API Gateway', port: '8080', url: 'http://localhost:8080/actuator/health', role: 'Routage & JWT' },
    { name: 'Worker IA (Swagger)', port: '8000', url: 'http://localhost:8000/docs', role: 'ViT-Tiny FastAPI' },
    { name: 'Keycloak IAM', port: '8180', url: 'http://localhost:8180', role: 'Comptes & rôles (realm olv2)' },
    { name: 'RabbitMQ Management', port: '15672', url: 'http://localhost:15672', role: 'Bus d’événements & DLQ' },
    { name: 'MinIO Console', port: '9001', url: 'http://localhost:9001', role: 'Stockage objet des images' },
  ];

  return (
    <>
      <div className="kpi-grid">
        <div className="kpi-card">
          <span className="kpi-label">Images traitées</span>
          <strong className="kpi-value">{images.length}</strong>
          <span className="kpi-sub">{invalidImages} bloquées qualité</span>
        </div>
        <div className="kpi-card">
          <span className="kpi-label">Diagnostics IA</span>
          <strong className="kpi-value">{diagnoses.length}</strong>
          <span className="kpi-sub">Taux d'abstention : {abstentionRate}%</span>
        </div>
        <div className="kpi-card kpi-warn">
          <span className="kpi-label">Validations en attente</span>
          <strong className="kpi-value">{pendingReviews}</strong>
          <span className="kpi-sub">{reviews.length - pendingReviews} traitées</span>
        </div>
        <div className="kpi-card kpi-danger">
          <span className="kpi-label">Alertes ouvertes</span>
          <strong className="kpi-value">{openAlerts}</strong>
          <span className="kpi-sub">{criticalAlerts} critique(s)</span>
        </div>
      </div>

      <nav className="subtabs">
        <button className={section === 'overview' ? 'active' : ''} onClick={() => setSection('overview')}>
          Supervision & Infra
        </button>
        <button className={section === 'agriculteur' ? 'active' : ''} onClick={() => setSection('agriculteur')}>
          Vue Agriculteur
        </button>
        <button className={section === 'agronome' ? 'active' : ''} onClick={() => setSection('agronome')}>
          Vue Agronome ({pendingReviews})
        </button>
      </nav>

      {section === 'overview' && (
        <div className="grid-2">
          <section className="card">
            <div className="section-head">
              <h2>Distribution des classes IA</h2>
              <button className="btn-secondary" onClick={onRefresh}>Rafraîchir</button>
            </div>
            {Object.keys(classDistribution).length === 0 ? (
              <p className="muted">Aucun diagnostic enregistré pour le moment.</p>
            ) : (
              <div className="prob-list">
                {Object.entries(classDistribution).map(([cls, count]) => {
                  const pct = diagnoses.length > 0 ? Math.round((count / diagnoses.length) * 100) : 0;
                  return (
                    <div key={cls} className="prob-row">
                      <span>{CLASS_LABELS[cls] || cls}</span>
                      <div className="bar-bg">
                        <div className="bar-fill" style={{ width: `${pct}%` }} />
                      </div>
                      <span>{count} ({pct}%)</span>
                    </div>
                  );
                })}
              </div>
            )}

            <h3 style={{ marginTop: 20 }}>Dernières images reçues</h3>
            {images.length === 0 ? (
              <p className="muted small">Aucune image.</p>
            ) : (
              <div className="stack">
                {images.slice(0, 4).map((img) => (
                  <div key={img.imageId} className="item-card compact-row">
                    <div>
                      <strong>{img.parcelleId}</strong> · {img.uploadedBy} · {img.qualityScore}/100
                    </div>
                    <span className={`badge ${img.imageInexploitable ? 'badge-red' : 'badge-green'}`}>
                      {img.imageInexploitable ? 'REJETÉE' : 'VALIDE'}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="card">
            <h2>Consoles d'infrastructure Docker</h2>
            <p className="muted small">Accès direct aux outils de supervision de la stack <code>olv2-platform</code>.</p>
            <div className="stack">
              {infraLinks.map((svc) => (
                <a
                  key={svc.port}
                  href={svc.url}
                  target="_blank"
                  rel="noreferrer"
                  className="infra-link"
                >
                  <div>
                    <strong>{svc.name}</strong>
                    <div className="muted small">{svc.role}</div>
                  </div>
                  <span className="badge badge-olive">:{svc.port}</span>
                </a>
              ))}
            </div>
          </section>
        </div>
      )}

      {section === 'agriculteur' && (
        <AgriculteurDashboard
          auth={auth}
          images={images}
          diagnoses={diagnoses}
          alerts={alerts}
          onRefresh={onRefresh}
          onError={onError}
        />
      )}

      {section === 'agronome' && (
        <AgronomeDashboard
          auth={auth}
          reviews={reviews}
          alerts={alerts}
          onRefresh={onRefresh}
          onError={onError}
        />
      )}
    </>
  );
}

/* ===========================
   APP SHELL & LOGIN
   =========================== */
export default function App() {
  const [auth, setAuth] = useState(null);
  const [username, setUsername] = useState('agriculteur');
  const [password, setPassword] = useState('agriculteur');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const [images, setImages] = useState([]);
  const [diagnoses, setDiagnoses] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [alerts, setAlerts] = useState([]);

  const primaryRole = auth ? resolvePrimaryRole(auth.roles) : null;

  async function refreshAll(token = auth?.token, role = primaryRole) {
    if (!token) return;
    try {
      const tasks = [
        listPlantImages(token).catch(() => []),
        listDiagnoses(token).catch(() => []),
        listAlerts(token).catch(() => []),
        role === 'AGRONOME' || role === 'ADMIN' ? listReviews(token).catch(() => []) : Promise.resolve([]),
      ];
      const [img, diag, al, rev] = await Promise.all(tasks);
      setImages(img || []);
      setDiagnoses(diag || []);
      setAlerts(al || []);
      setReviews(rev || []);
    } catch (e) {
      setError(e.message);
    }
  }

  useEffect(() => {
    if (auth?.token) {
      void refreshAll(auth.token, primaryRole);
    }
  }, [auth, primaryRole]);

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

  if (!auth) {
    return (
      <div className="login-shell">
        <div className="card login-card">
          <h1>OLV-2</h1>
          <p className="subtitle">Diagnostic précoce des maladies de l'olivier — 3 espaces métier dédiés</p>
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

  const meta = ROLE_META[primaryRole];

  return (
    <div className="app-shell">
      <header className="topbar">
        <div>
          <strong>OLV-2</strong> — {meta.space}
        </div>
        <div className="user-pill">
          <span className={`badge ${meta.badge}`}>{meta.label}</span>
          <span>{auth.username}</span>
          <button
            className="btn-secondary"
            onClick={() => {
              setAuth(null);
              setError('');
            }}
          >
            Déconnexion
          </button>
        </div>
      </header>

      <main className="container">
        {error && <div className="alert-error">{error}</div>}

        {primaryRole === 'AGRICULTEUR' && (
          <AgriculteurDashboard
            auth={auth}
            images={images}
            diagnoses={diagnoses}
            alerts={alerts}
            onRefresh={() => refreshAll()}
            onError={setError}
          />
        )}

        {primaryRole === 'AGRONOME' && (
          <AgronomeDashboard
            auth={auth}
            reviews={reviews}
            alerts={alerts}
            onRefresh={() => refreshAll()}
            onError={setError}
          />
        )}

        {primaryRole === 'ADMIN' && (
          <AdminDashboard
            auth={auth}
            images={images}
            diagnoses={diagnoses}
            reviews={reviews}
            alerts={alerts}
            onRefresh={() => refreshAll()}
            onError={setError}
          />
        )}
      </main>
    </div>
  );
}
