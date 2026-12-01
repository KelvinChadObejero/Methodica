import { useRef, useState } from "react";
import {
  materialQuiz,
  MAX_MATERIAL_BYTES,
  MAX_MATERIAL_CHARACTERS,
} from "../../../backend/src/study";
import type { SessionStudy } from "../types";

export default function StudyNotes({
  study,
  disabled,
  onChange,
}: {
  study?: SessionStudy;
  disabled: boolean;
  onChange: (study: SessionStudy) => void;
}) {
  const [error, setError] = useState("");
  const [reading, setReading] = useState(false);
  const current = useRef(study);
  current.current = study;
  const value = study || { lesson: "", notes: "" };
  return (
    <details className="card study-notes" open={!!study}>
      <summary>
        Lesson notes & study material <span className="muted">(optional)</span>
      </summary>
      <p className="muted">
        Keep notes for this subject or lesson. Upload study material to get a short recall quiz when
        your timer ends.
      </p>
      <fieldset disabled={disabled || reading}>
        <label className="field-label">
          Lesson or topic
          <input
            value={value.lesson}
            maxLength={120}
            placeholder="e.g. Cell structure"
            onChange={(event) => onChange({ ...value, lesson: event.target.value })}
          />
        </label>
        <label className="field-label">
          Study notes
          <textarea
            rows={5}
            value={value.notes}
            maxLength={5000}
            placeholder="Key ideas, examples, and questions to revisit…"
            onChange={(event) => onChange({ ...value, notes: event.target.value })}
          />
        </label>
        <label className="field-label">
          Upload study material
          <input
            type="file"
            accept=".txt,.md,text/plain,text/markdown"
            aria-describedby="material-help"
            onChange={async (event) => {
              const file = event.target.files?.[0];
              event.target.value = "";
              if (!file) return;
              setError("");
              if (!/\.(txt|md)$/i.test(file.name) || file.size > MAX_MATERIAL_BYTES) {
                setError("Choose a plain-text (.txt) or Markdown (.md) file up to 64 KB.");
                return;
              }
              setReading(true);
              try {
                const text = (await file.text()).replace(/^\uFEFF/, "").trim();
                if (
                  text.length > MAX_MATERIAL_CHARACTERS ||
                  text.includes("\u0000") ||
                  !materialQuiz(text).length
                )
                  throw new Error(
                    "Choose readable text up to 50,000 characters, with at least one complete sentence of six or more words."
                  );
                onChange({
                  ...(current.current || { lesson: "", notes: "" }),
                  material: { name: file.name, text },
                  quizAnswers: undefined,
                });
              } catch (cause) {
                setError(
                  cause instanceof Error
                    ? cause.message
                    : "This file could not be read. Try another file."
                );
              } finally {
                setReading(false);
              }
            }}
          />
        </label>
        <p id="material-help" className="muted">
          Text or Markdown · up to 64 KB / 50,000 characters. The quiz uses sentences from this
          file. Saved privately with this session in your selected workspace.
        </p>
        {value.material && (
          <div className="material-attached">
            <span>
              {value.material.name} · {materialQuiz(value.material.text).length} quiz questions
              ready
            </span>
            <button
              type="button"
              className="btn ghost"
              onClick={() => {
                onChange({ lesson: value.lesson, notes: value.notes });
                setError("");
              }}
            >
              Remove material
            </button>
          </div>
        )}
      </fieldset>
      {reading && <p role="status">Reading study material…</p>}
      {error && <p role="alert">{error}</p>}
    </details>
  );
}
