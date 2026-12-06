import { useEffect, useReducer, useRef, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router';
import { ApiError } from '../../api/client';
import { analyzeCv } from '../../api/endpoints/cv';
import { startSession } from '../../api/endpoints/sessions';
import { Icon } from '../../components/ui/Icon';
import { activate } from '../../lib/activate';
import { DIFFICULTIES, INTERVIEW_TYPES, QUICK_POSITIONS } from '../../lib/constants';
import { durationEstimate } from '../../lib/format';
import { errorMessage } from '../auth/errorMessage';
import { CvUpload } from './CvUpload';
import { initialSetupState, setupReducer } from './setupReducer';

const STEPS = ['1. Type', '2. Position', '3. Level', '4. Length', '5. Launch'];
const FALLBACK_DELAY_MS = 2500;

/** Message d'échec de l'analyse, suivi du basculement en configuration manuelle (setup.js). */
function cvFailure(error: unknown): string {
  if (error instanceof ApiError) {
    return error.body?.error
      ? `${error.body.error} Switching to manual setup.`
      : 'CV analysis failed. Switching to manual setup.';
  }
  return 'Network error during CV analysis. Switching to manual setup.';
}

/** Copie de setup.xhtml et setup.js, lancée sur le parcours adaptatif (E1). */
export function SetupPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const [state, dispatch] = useReducer(setupReducer, params.get('type'), initialSetupState);
  const [launching, setLaunching] = useState(false);
  const [launchError, setLaunchError] = useState<string | null>(null);
  const fallbackTimer = useRef<number | undefined>(undefined);

  useEffect(() => () => window.clearTimeout(fallbackTimer.current), []);

  const analyze = async () => {
    if (!state.cvFile) return;
    dispatch({ type: 'cvAnalyzing' });
    try {
      dispatch({ type: 'cvSucceeded', recommendation: await analyzeCv(state.cvFile) });
    } catch (error) {
      dispatch({ type: 'cvFailed', message: cvFailure(error) });
      fallbackTimer.current = window.setTimeout(
        () => dispatch({ type: 'cvFallbackToManual' }),
        FALLBACK_DELAY_MS,
      );
    }
  };

  const launch = async () => {
    setLaunching(true);
    setLaunchError(null);
    try {
      const { sessionId } = await startSession({
        type: state.type,
        position: state.position,
        difficulty: state.difficulty,
        questionCount: state.count,
      });
      await navigate(`/session/${sessionId}`);
    } catch (error) {
      setLaunchError(`Failed to start session: ${errorMessage(error, 'Network error')}`);
      setLaunching(false);
    }
  };

  const { step, mode } = state;
  const badge = state.aiSuggested && <span className="ai-suggested-badge">AI suggested</span>;

  return (
    <>
      <div className="page-header">
        <div>
          <h2 className="page-title">Setup Interview</h2>
          <p className="page-subtitle">Configure your practice session</p>
        </div>
      </div>

      {mode === 'manual' && (
        <div className="step-indicator">
          {STEPS.map((label, i) => (
            <StepLabel key={label} label={label} active={i < step} last={i === STEPS.length - 1} />
          ))}
        </div>
      )}

      {launchError && (
        <div className="alert-error" role="alert">
          {launchError}
        </div>
      )}

      {mode === 'gateway' && (
        <div className="step-panel">
          <h3 className="mb-4">How would you like to set up your interview?</h3>
          <div className="row g-3">
            <div className="col-md-6">
              <div
                className="type-card card-dark text-center gateway-card"
                {...activate(() => dispatch({ type: 'chooseCv' }))}
              >
                <div className="type-icon">
                  <Icon name="file-earmark-person" />
                </div>
                <div className="type-name mb-2">Upload My CV</div>
                <p className="text-secondary gateway-card-desc">
                  Let AI analyse your CV and recommend the best configuration
                </p>
              </div>
            </div>
            <div className="col-md-6">
              <div
                className="type-card card-dark text-center gateway-card"
                {...activate(() => dispatch({ type: 'chooseManual' }))}
              >
                <div className="type-icon">
                  <Icon name="sliders" />
                </div>
                <div className="type-name mb-2">Configure Manually</div>
                <p className="text-secondary gateway-card-desc">
                  Choose your interview type, role and difficulty yourself
                </p>
              </div>
            </div>
          </div>
        </div>
      )}

      {mode === 'cv' && (
        <div className="step-panel">
          <CvUpload state={state} dispatch={dispatch} onAnalyze={() => void analyze()} />
        </div>
      )}

      {mode === 'manual' && step === 1 && (
        <div className="step-panel">
          <h3 className="mb-4">Choose Interview Type</h3>
          <div className="type-cards row g-3">
            {INTERVIEW_TYPES.map((t) => (
              <div className="col-md-4" key={t.value}>
                <div
                  className={`type-card card-dark${state.type === t.value ? ' selected' : ''}`}
                  aria-pressed={state.type === t.value}
                  {...activate(() => dispatch({ type: 'selectType', value: t.value }))}
                >
                  <div className="type-icon">
                    <Icon name={t.icon} />
                  </div>
                  <div className="type-name">{t.label}</div>
                </div>
              </div>
            ))}
          </div>
          <div className="mt-4">
            <button
              type="button"
              className="btn-primary-custom"
              onClick={() => dispatch({ type: 'next', from: 1 })}
            >
              Next →
            </button>
          </div>
        </div>
      )}

      {mode === 'manual' && step === 2 && (
        <div className="step-panel">
          <h3 className="mb-4">Target Job Position</h3>
          <input
            id="position"
            aria-label="Target job position"
            className="form-control-custom"
            placeholder="e.g. Software Engineer, Data Scientist..."
            value={state.position}
            onChange={(e) => dispatch({ type: 'setPosition', value: e.target.value })}
          />
          <div className="quick-positions mt-3">
            {QUICK_POSITIONS.map((p) => (
              <span
                key={p}
                className="position-chip"
                {...activate(() => dispatch({ type: 'setPosition', value: p }))}
              >
                {p}
              </span>
            ))}
          </div>
          {state.positionError && (
            <div className="alert-error mt-3" role="alert">
              Please enter a job position
            </div>
          )}
          <div className="step-actions mt-4">
            <button
              type="button"
              className="btn-secondary-custom"
              onClick={() => dispatch({ type: 'goTo', step: 1 })}
            >
              ← Back
            </button>
            <button
              type="button"
              className="btn-primary-custom"
              onClick={() => dispatch({ type: 'next', from: 2 })}
            >
              Next →
            </button>
          </div>
        </div>
      )}

      {mode === 'manual' && step === 3 && (
        <div className="step-panel">
          <h3 className="mb-4">Select Difficulty Level</h3>
          <div className="difficulty-selector">
            {DIFFICULTIES.map((d) => (
              <div
                key={d.value}
                className={`difficulty-option${state.difficulty === d.value ? ' selected' : ''}`}
                aria-pressed={state.difficulty === d.value}
                {...activate(() => dispatch({ type: 'selectDifficulty', value: d.value }))}
              >
                <div className="diff-label">{d.label}</div>
                <div className="diff-desc text-secondary">{d.description}</div>
              </div>
            ))}
          </div>
          <div className="step-actions mt-4">
            <button
              type="button"
              className="btn-secondary-custom"
              onClick={() => dispatch({ type: 'goTo', step: 2 })}
            >
              ← Back
            </button>
            <button
              type="button"
              className="btn-primary-custom"
              onClick={() => dispatch({ type: 'next', from: 3 })}
            >
              Next →
            </button>
          </div>
        </div>
      )}

      {mode === 'manual' && step === 4 && (
        <div className="step-panel">
          <h3 className="mb-4">Number of Questions</h3>
          <input
            type="range"
            min={5}
            max={20}
            step={5}
            aria-label="Number of questions"
            className="range-custom w-100"
            value={state.count}
            onChange={(e) => dispatch({ type: 'setCount', value: Number(e.target.value) })}
          />
          <div className="count-display mt-3">
            <span className="font-mono count-value">{state.count}</span>
            <span className="text-secondary ms-2">questions</span>
            <span className="text-secondary ms-3">{durationEstimate(state.count)}</span>
          </div>
          <div className="step-actions mt-4">
            <button
              type="button"
              className="btn-secondary-custom"
              onClick={() => dispatch({ type: 'goTo', step: 3 })}
            >
              ← Back
            </button>
            <button
              type="button"
              className="btn-primary-custom"
              onClick={() => dispatch({ type: 'next', from: 4 })}
            >
              Next →
            </button>
          </div>
        </div>
      )}

      {mode === 'manual' && step === 5 && (
        <div className="step-panel">
          <h3 className="mb-4">Ready to Start?</h3>
          <div className="confirm-card card-dark p-4 mb-4">
            <div className="confirm-row">
              <span className="text-secondary">Type</span>
              <span className="confirm-value">
                <span className="font-display" data-testid="confirm-type">
                  {state.type}
                </span>
                {badge}
              </span>
            </div>
            <div className="confirm-row">
              <span className="text-secondary">Position</span>
              <span className="confirm-value">
                <span className="font-display" data-testid="confirm-position">
                  {state.position}
                </span>
                {badge}
              </span>
            </div>
            <div className="confirm-row">
              <span className="text-secondary">Level</span>
              <span className="confirm-value">
                <span className="font-display" data-testid="confirm-difficulty">
                  {state.difficulty}
                </span>
                {badge}
              </span>
            </div>
            <div className="confirm-row">
              <span className="text-secondary">Questions</span>
              <span className="font-mono">{state.count} questions</span>
            </div>
          </div>

          {state.aiSuggested?.reasoning && (
            <div className="cv-reasoning-card mb-4">
              <div className="cv-reasoning-title">AI Analysis</div>
              <p className="cv-reasoning-text">{state.aiSuggested.reasoning}</p>
              <p className="cv-reasoning-note">
                You can still adjust any field by going back through the steps.
              </p>
            </div>
          )}

          <div className="step-actions">
            <button
              type="button"
              className="btn-secondary-custom"
              onClick={() => dispatch({ type: 'goTo', step: 4 })}
            >
              ← Back
            </button>
            <button
              type="button"
              className="btn-primary-custom btn-launch"
              disabled={launching}
              aria-busy={launching}
              onClick={() => void launch()}
            >
              {launching && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}
              Launch Interview
            </button>
          </div>
        </div>
      )}
    </>
  );
}

function StepLabel({ label, active, last }: { label: string; active: boolean; last: boolean }) {
  return (
    <>
      <div className={`step${active ? ' active' : ''}`}>{label}</div>
      {!last && <div className="step-line" />}
    </>
  );
}
