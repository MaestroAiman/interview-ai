import { useCallback, useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, Navigate, useNavigate, useParams } from 'react-router';
import { endSession, getSessionState, submitAnswer } from '../../api/endpoints/sessions';
import { queryKeys } from '../../api/queryKeys';
import type { Feedback, Question } from '../../api/types';
import { Icon } from '../../components/ui/Icon';
import { QueryError } from '../../components/ui/QueryError';
import { Spinner } from '../../components/ui/Spinner';
import { difficultyLabel, SESSION_TIMER_SECONDS, typeLabel } from '../../lib/constants';
import { errorMessage } from '../auth/errorMessage';
import { FeedbackPanel } from './FeedbackPanel';
import { sessionView, type AnsweredQuestion } from './sessionState';
import { useCountdown } from './useCountdown';
import { useSpeechRecognition } from './useSpeechRecognition';

const TIMER_CIRCUMFERENCE = 2 * Math.PI * 45;
const NEXT_QUESTION_DELAY_MS = 500;
const RESULTS_DELAY_MS = 1000;

/** Copie de session.xhtml et session.js sur le parcours adaptatif (E1). */
export function SessionPage() {
  const { sessionId = '' } = useParams();
  const { data, error, isPending } = useQuery({
    queryKey: queryKeys.session(sessionId),
    queryFn: ({ signal }) => getSessionState(sessionId, signal),
    // L'état local de la page fait foi une fois la session chargée.
    staleTime: Infinity,
    gcTime: 0,
  });

  if (error) return <QueryError error={error} />;
  if (isPending) return <Spinner />;
  if (data.session.status === 'COMPLETED') return <Navigate to={`/results/${sessionId}`} replace />;
  return <SessionRunner sessionId={sessionId} state={data} />;
}

interface Pending {
  feedback: Feedback;
  next: Question | null;
}

function SessionRunner({
  sessionId,
  state,
}: {
  sessionId: string;
  state: Parameters<typeof sessionView>[0];
}) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const initial = sessionView(state);
  const { session, totalQuestions } = state;

  const [question, setQuestion] = useState<Question | null>(initial.current);
  const [questionKey, setQuestionKey] = useState(0);
  const [index, setIndex] = useState(initial.index);
  const [previous, setPrevious] = useState<AnsweredQuestion | null>(initial.previous);
  const [answer, setAnswer] = useState('');
  const [sending, setSending] = useState(false);
  // Entre « Next Question » et l'apparition de la question suivante (500 ms), l'envoi reste bloqué,
  // comme sendBtn.disabled dans session.js : sinon la réponse partirait sur la question précédente.
  const [transitioning, setTransitioning] = useState(false);
  const [sendError, setSendError] = useState<string | null>(null);
  const [pending, setPending] = useState<Pending | null>(null);
  const [ending, setEnding] = useState(false);
  const abort = useRef<AbortController | null>(null);
  const timers = useRef<number[]>([]);
  const answerRef = useRef(answer);
  useEffect(() => {
    answerRef.current = answer;
  }, [answer]);

  useEffect(
    () => () => {
      abort.current?.abort();
      timers.current.forEach((t) => window.clearTimeout(t));
    },
    [],
  );

  const speech = useSpeechRecognition(setAnswer);
  // À 0 s, la réponse en cours est envoyée (session.js) ; la référence évite de déclarer submit avant le minuteur.
  const submitOnExpire = useRef<() => void>(() => undefined);
  const countdown = useCountdown(SESSION_TIMER_SECONDS, () => submitOnExpire.current());
  const { restart } = countdown;

  const submit = useCallback(async () => {
    const text = answerRef.current.trim();
    if (!text || !question || sending || pending || transitioning) return;
    countdown.stop();
    speech.stop();
    setAnswer('');
    setSending(true);
    setSendError(null);
    abort.current = new AbortController();
    try {
      const result = await submitAnswer(
        sessionId,
        { questionId: question.id, answerText: text },
        abort.current.signal,
      );
      setPending({ feedback: result.feedback, next: result.nextQuestion });
      void queryClient.invalidateQueries({ queryKey: queryKeys.historyAll });
      void queryClient.invalidateQueries({ queryKey: queryKeys.dashboard });
    } catch (e) {
      if (e instanceof DOMException && e.name === 'AbortError') return;
      // E7 : la réponse est restaurée (le legacy la perdait).
      setAnswer(text);
      setSendError(errorMessage(e, 'Network error. Your answer was not sent.'));
    } finally {
      setSending(false);
    }
    // countdown et speech sont stables ; la dépendance à leurs objets relancerait l'effet du minuteur.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [question, sending, pending, transitioning, sessionId, queryClient]);

  useEffect(() => {
    submitOnExpire.current = () => void submit();
  }, [submit]);

  useEffect(() => {
    if (question) restart();
  }, [question, restart]);

  const next = () => {
    if (!pending) return;
    const { feedback, next: nextQuestion } = pending;
    setPending(null);
    if (nextQuestion) {
      if (question) setPrevious({ index, text: question.content, score: feedback.overallScore });
      setIndex((i) => i + 1);
      setTransitioning(true);
      timers.current.push(
        window.setTimeout(() => {
          setQuestion(nextQuestion);
          setQuestionKey((k) => k + 1);
          setTransitioning(false);
        }, NEXT_QUESTION_DELAY_MS),
      );
    } else {
      void queryClient.invalidateQueries({ queryKey: queryKeys.progress });
      timers.current.push(window.setTimeout(() => void navigate(`/results/${sessionId}`), RESULTS_DELAY_MS));
    }
  };

  const end = async () => {
    setEnding(true);
    try {
      await endSession(sessionId);
      await navigate(`/results/${sessionId}`);
    } catch (e) {
      setSendError(errorMessage(e, 'Could not end the session.'));
      setEnding(false);
    }
  };

  const onKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && event.ctrlKey) {
      event.preventDefault();
      void submit();
    }
  };

  const { seconds } = countdown;
  const timerColor = seconds > 30 ? '#10B981' : seconds > 10 ? '#F59E0B' : '#F43F5E';
  const progress = totalQuestions > 0 ? (index / totalQuestions) * 100 : 0;

  return (
    <div className="session-mf-shell">
      <header className="session-mf-header">
        <div className="session-mf-breadcrumb">
          <span className="font-display">{session.position}</span>
          <span className="session-mf-sep">/</span>
          <span className="text-secondary">
            {typeLabel(session.type)} · {difficultyLabel(session.difficulty)}
          </span>
        </div>

        <div className="session-mf-progress">
          <span className="font-mono session-mf-qlabel">
            QUESTION <span data-testid="question-index">{index}</span> / {totalQuestions}
          </span>
          <div className="progress-bar-custom session-mf-bar">
            <div className="progress-fill" style={{ width: `${progress}%` }} />
          </div>
        </div>

        <div className="session-mf-timer" role="timer" aria-label={`${seconds} seconds left`}>
          <svg className="timer-circle-sm" viewBox="0 0 100 100" aria-hidden="true">
            <circle cx="50" cy="50" r="45" className="timer-track" />
            <circle
              cx="50"
              cy="50"
              r="45"
              className="timer-progress"
              style={{
                strokeDasharray: TIMER_CIRCUMFERENCE,
                strokeDashoffset: TIMER_CIRCUMFERENCE * (1 - seconds / SESSION_TIMER_SECONDS),
                stroke: timerColor,
              }}
            />
          </svg>
          <span className="font-mono">{seconds}</span>
        </div>

        <Link to="/dashboard" className="btn-secondary-custom session-mf-quit">
          Quit
        </Link>
      </header>

      {/* L'id est ciblé par session.css (#sessionBody.has-feedback). */}
      <div id="sessionBody" className={`session-mf-body${pending ? ' has-feedback' : ''}`}>
        <div className="session-mf-main">
          <div className="session-mf-inner">
            {previous && (
              <div className="question-faded">
                <div className="question-faded-label font-mono">
                  QUESTION {previous.index} · ANSWERED · {previous.score.toFixed(1)}
                </div>
                <div className="question-faded-text">{previous.text}</div>
              </div>
            )}
            <div className="question-divider" />

            <div className="question-current">
              <div className="question-avatar">AI</div>
              <div className="question-current-wrap">
                {question ? (
                  <div
                    key={questionKey}
                    className={`question-current-text${questionKey > 0 ? ' animate-in' : ''}`}
                  >
                    {question.content}
                  </div>
                ) : (
                  <div className="question-current-text">
                    All generated questions have been answered.{' '}
                    <button
                      type="button"
                      className="btn-primary-custom"
                      disabled={ending}
                      onClick={() => void end()}
                    >
                      End session
                    </button>
                  </div>
                )}
              </div>
            </div>

            <div className="input-area">
              {sendError && (
                <div className="alert-error" role="alert">
                  {sendError}
                </div>
              )}
              <div className="input-row">
                <button
                  type="button"
                  className="btn-mic"
                  title="Record voice answer"
                  aria-label="Record voice answer"
                  aria-pressed={speech.isRecording}
                  onClick={speech.toggle}
                >
                  <Icon name={speech.isRecording ? 'stop-fill' : 'mic-fill'} />
                  <span className="mic-pulse" style={{ display: speech.isRecording ? 'block' : 'none' }} />
                </button>
                <textarea
                  className="answer-textarea"
                  aria-label="Your answer"
                  placeholder="Type your answer here, or use the mic..."
                  rows={3}
                  value={answer}
                  onChange={(e) => setAnswer(e.target.value)}
                  onKeyDown={onKeyDown}
                />
                <button
                  type="button"
                  className={`btn-send${sending ? ' is-loading' : ''}`}
                  aria-label="Send answer"
                  disabled={sending || !question || pending !== null || transitioning}
                  onClick={() => void submit()}
                >
                  <Icon name="send-fill" />
                </button>
              </div>
              <div className="input-hint text-secondary small">
                Type or speak your answer · Ctrl+Enter to send
              </div>
            </div>
          </div>
        </div>

        <FeedbackPanel feedback={pending?.feedback ?? null} onNext={next} />
      </div>
    </div>
  );
}
