import { useRef, type Dispatch, type DragEvent } from 'react';
import { Icon } from '../../components/ui/Icon';
import type { SetupAction, SetupState } from './setupReducer';

interface Props {
  state: SetupState;
  dispatch: Dispatch<SetupAction>;
  onAnalyze: () => void;
}

/** Zone « Upload Your CV » de setup.xhtml (dépôt, aperçu, analyse, erreur). */
export function CvUpload({ state, dispatch, onAnalyze }: Props) {
  const input = useRef<HTMLInputElement>(null);
  // Le clic sur la zone ouvre le sélecteur de fichiers (lien « click to browse » du legacy).
  const browse = () => input.current?.click();
  const { cvFile, cvStatus, cvError } = state;
  const analyzing = cvStatus === 'analyzing';

  const onDrop = (event: DragEvent) => {
    event.preventDefault();
    dispatch({ type: 'dragOver', value: false });
    const file = event.dataTransfer.files[0];
    if (file) dispatch({ type: 'cvFile', file });
  };
  const clear = () => {
    if (input.current) input.current.value = '';
    dispatch({ type: 'cvClear' });
  };
  const back = () => {
    if (input.current) input.current.value = '';
    dispatch({ type: 'backToGateway' });
  };

  return (
    <div className="mt-4">
      <h3 className="mb-3">Upload Your CV</h3>

      <div
        className={`card-dark cv-drop-zone${state.dragOver ? ' is-dragover' : ''}`}
        aria-label="Upload your CV (PDF, max 5 MB)"
        onDragOver={(e) => {
          e.preventDefault();
          dispatch({ type: 'dragOver', value: true });
        }}
        onDragLeave={() => dispatch({ type: 'dragOver', value: false })}
        onDrop={onDrop}
        role="button"
        tabIndex={0}
        onClick={browse}
        onKeyDown={(e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            browse();
          }
        }}
      >
        <Icon name="paperclip" className="cv-drop-icon" />
        <p className="cv-drop-text">
          Drag and drop your CV here, or <span className="cv-browse">click to browse</span>
        </p>
        <p className="cv-drop-hint">PDF only · Max 5 MB</p>
      </div>
      <input
        ref={input}
        type="file"
        accept=".pdf"
        className="cv-file-input"
        data-testid="cv-file-input"
        onChange={(e) => {
          const file = e.target.files?.[0];
          if (file) dispatch({ type: 'cvFile', file });
        }}
      />

      {cvFile && !analyzing && (
        <div className="cv-file-preview mt-3">
          <Icon name="file-earmark-text" className="cv-file-icon" />
          <div className="cv-file-info">
            <div className="cv-file-name">{cvFile.name}</div>
            <div className="cv-file-size">{(cvFile.size / 1024).toFixed(1)} KB</div>
          </div>
          <button
            type="button"
            className="btn-secondary-custom cv-clear-btn"
            aria-label="Remove file"
            onClick={clear}
          >
            <Icon name="x-lg" />
          </button>
        </div>
      )}

      {analyzing && (
        <div className="cv-analyzing mt-3">
          <div
            className="spinner-border spinner-border-sm text-primary"
            role="status"
            aria-label="Analysing"
          />
          <span>Analysing your CV with AI…</span>
        </div>
      )}

      {cvError && (
        <div className="alert-error mt-3" role="alert">
          {cvError}
        </div>
      )}

      <div className="step-actions mt-4">
        <button type="button" className="btn-secondary-custom" onClick={back}>
          ← Back
        </button>
        <button
          type="button"
          className="btn-primary-custom"
          disabled={!cvFile || analyzing}
          onClick={onAnalyze}
        >
          Analyse CV →
        </button>
      </div>
    </div>
  );
}
