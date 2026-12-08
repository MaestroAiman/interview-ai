import { useCallback, useEffect, useRef, useState } from 'react';

// Web Speech API (préfixée dans Chrome), absente des types DOM standard.
interface SpeechRecognitionResultLike {
  0: { transcript: string };
}
interface SpeechRecognitionEventLike {
  results: ArrayLike<SpeechRecognitionResultLike>;
}
interface SpeechRecognitionLike {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
}
type SpeechRecognitionCtor = new () => SpeechRecognitionLike;

function recognitionCtor(): SpeechRecognitionCtor | undefined {
  const w = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition;
}

export const UNSUPPORTED_MESSAGE = 'Voice recognition is not supported in this browser. Use Chrome.';

/** Dictée de session.js : fr-FR, résultats intermédiaires, non continue. */
export function useSpeechRecognition(onTranscript: (text: string) => void) {
  const [isRecording, setRecording] = useState(false);
  const recognition = useRef<SpeechRecognitionLike | null>(null);
  const transcript = useRef(onTranscript);
  useEffect(() => {
    transcript.current = onTranscript;
  }, [onTranscript]);

  const stop = useCallback(() => {
    recognition.current?.stop();
    setRecording(false);
  }, []);

  const toggle = useCallback(() => {
    const Ctor = recognitionCtor();
    if (!Ctor) {
      window.alert(UNSUPPORTED_MESSAGE);
      return;
    }
    if (isRecording) {
      stop();
      return;
    }
    if (recognition.current) {
      recognition.current.onresult = null;
      recognition.current.onend = null;
    }
    const r = new Ctor();
    r.lang = 'fr-FR';
    r.continuous = false;
    r.interimResults = true;
    r.onresult = (event) =>
      transcript.current(
        Array.from(event.results)
          .map((res) => res[0].transcript)
          .join(''),
      );
    r.onend = () => setRecording(false);
    recognition.current = r;
    r.start();
    setRecording(true);
  }, [isRecording, stop]);

  useEffect(
    () => () => {
      const r = recognition.current;
      if (r) {
        r.onresult = null;
        r.onend = null;
        r.stop();
      }
    },
    [],
  );

  return { isRecording, toggle, stop };
}
