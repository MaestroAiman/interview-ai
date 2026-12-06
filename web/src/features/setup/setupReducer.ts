// État de setup.xhtml + setup.js (§7.7) : passerelle, analyse de CV, puis 5 étapes.
import type { CvAnalysis } from '../../api/types';
import { isInterviewType } from '../../lib/constants';

export type SetupMode = 'gateway' | 'cv' | 'manual';
export type CvStatus = 'idle' | 'analyzing' | 'error';

export interface AiSuggestion {
  reasoning: string;
}

export interface SetupState {
  mode: SetupMode;
  /** 0 = passerelle ou CV, 1 à 5 = étapes. */
  step: number;
  /** Code brut (le legacy accepte aussi une valeur proposée par l'IA hors enum). */
  type: string;
  position: string;
  difficulty: string;
  count: number;
  cvFile: File | null;
  cvStatus: CvStatus;
  cvError: string | null;
  dragOver: boolean;
  aiSuggested: AiSuggestion | null;
  positionError: boolean;
}

export type SetupAction =
  | { type: 'chooseCv' }
  | { type: 'chooseManual' }
  | { type: 'backToGateway' }
  | { type: 'goTo'; step: number }
  | { type: 'next'; from: number }
  | { type: 'selectType'; value: string }
  | { type: 'setPosition'; value: string }
  | { type: 'selectDifficulty'; value: string }
  | { type: 'setCount'; value: number }
  | { type: 'dragOver'; value: boolean }
  | { type: 'cvFile'; file: File }
  | { type: 'cvClear' }
  | { type: 'cvAnalyzing' }
  | { type: 'cvFailed'; message: string }
  | { type: 'cvFallbackToManual' }
  | { type: 'cvSucceeded'; recommendation: CvAnalysis };

export const MAX_CV_BYTES = 5 * 1024 * 1024;

export function initialSetupState(requestedType: string | null): SetupState {
  const base: SetupState = {
    mode: 'gateway',
    step: 0,
    type: 'TECHNICAL',
    position: '',
    difficulty: 'MID',
    count: 10,
    cvFile: null,
    cvStatus: 'idle',
    cvError: null,
    dragOver: false,
    aiSuggested: null,
    positionError: false,
  };
  // Lien « Quick Start » du dashboard : on saute la passerelle avec ce type présélectionné.
  return isInterviewType(requestedType) ? { ...base, mode: 'manual', step: 1, type: requestedType } : base;
}

export function setupReducer(state: SetupState, action: SetupAction): SetupState {
  switch (action.type) {
    case 'chooseCv':
      return { ...state, mode: 'cv' };
    case 'chooseManual':
      return { ...state, mode: 'manual', step: 1, aiSuggested: null };
    case 'backToGateway':
      return { ...state, mode: 'gateway', cvFile: null, cvStatus: 'idle', cvError: null };
    case 'goTo':
      return { ...state, step: action.step, positionError: false };
    case 'next':
      if (action.from === 2 && !state.position.trim()) return { ...state, positionError: true };
      return { ...state, step: action.from + 1, positionError: false };
    case 'selectType':
      return { ...state, type: action.value };
    case 'setPosition':
      return { ...state, position: action.value, positionError: false };
    case 'selectDifficulty':
      return { ...state, difficulty: action.value };
    case 'setCount':
      return { ...state, count: action.value };
    case 'dragOver':
      return { ...state, dragOver: action.value };
    case 'cvFile': {
      const { file } = action;
      if (!file.name.toLowerCase().endsWith('.pdf')) {
        return { ...state, dragOver: false, cvStatus: 'error', cvError: 'Only PDF files are accepted.' };
      }
      if (file.size > MAX_CV_BYTES) {
        return {
          ...state,
          dragOver: false,
          cvStatus: 'error',
          cvError: 'File is too large. Maximum allowed size is 5 MB.',
        };
      }
      return { ...state, dragOver: false, cvFile: file, cvStatus: 'idle', cvError: null };
    }
    case 'cvClear':
      return { ...state, cvFile: null, cvStatus: 'idle', cvError: null };
    case 'cvAnalyzing':
      return { ...state, cvStatus: 'analyzing', cvError: null };
    case 'cvFailed':
      return { ...state, cvStatus: 'error', cvError: action.message };
    case 'cvFallbackToManual':
      return { ...state, mode: 'manual', step: 1, aiSuggested: null };
    case 'cvSucceeded': {
      const r = action.recommendation;
      return {
        ...state,
        mode: 'manual',
        step: 5,
        cvStatus: 'idle',
        type: (r.type || 'TECHNICAL').toUpperCase(),
        position: (r.position || '').trim(),
        difficulty: (r.difficulty || 'MID').toUpperCase(),
        aiSuggested: { reasoning: r.reasoning || '' },
      };
    }
  }
}
