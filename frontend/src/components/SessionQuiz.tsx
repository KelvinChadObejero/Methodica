import { correctAnswer, materialQuiz } from "../../../backend/src/study";
import type { SessionStudy } from "../types";

export default function SessionQuiz({
  study,
  answers,
  disabled,
  onAnswers,
  onComplete,
  onSkip,
}: {
  study: SessionStudy;
  answers: string[];
  disabled: boolean;
  onAnswers: (answers: string[]) => void;
  onComplete: () => void;
  onSkip: () => void;
}) {
  const questions = materialQuiz(study.material!.text);
  return (
    <div className="card session-quiz">
      <div className="eyebrow">A QUICK RECALL CHECK</div>
      <h2>What stayed with you?</h2>
      <p>
        Fill in the missing word in each sentence from {study.material!.name}. Your timer has
        stopped; quiz time is not added to your session.
      </p>
      <form
        onSubmit={(event) => {
          event.preventDefault();
          onComplete();
        }}
      >
        <fieldset disabled={disabled}>
          {questions.map((question, index) => (
            <label className="field-label quiz-question" key={index}>
              <span>
                {index + 1}. {question.prompt}
              </span>
              <input
                aria-label={`Answer ${index + 1}`}
                value={answers[index] || ""}
                maxLength={120}
                autoComplete="off"
                onChange={(event) => {
                  const next = questions.map((_, i) => answers[i] || "");
                  next[index] = event.target.value;
                  onAnswers(next);
                }}
              />
            </label>
          ))}
          <div className="inline-actions">
            <button className="btn" type="submit">
              Check answers & save session
            </button>
            <button className="btn ghost" type="button" onClick={onSkip}>
              Skip quiz & save session
            </button>
          </div>
        </fieldset>
      </form>
    </div>
  );
}

export function QuizResults({ study }: { study: SessionStudy }) {
  if (!study.material || !study.quizAnswers) return null;
  const questions = materialQuiz(study.material.text);
  const score = questions.filter((question, index) =>
    correctAnswer(study.quizAnswers![index], question.answer)
  ).length;
  return (
    <div className="quiz-results">
      <h3>
        Recall quiz: {score}/{questions.length}
      </h3>
      <p className="muted">A word recall check based on your uploaded material.</p>
      <ol>
        {questions.map((question, index) => (
          <li key={index}>
            <p>{question.source}</p>
            <p className="muted">
              Your answer: {study.quizAnswers![index] || "No answer"} ·{" "}
              {correctAnswer(study.quizAnswers![index], question.answer)
                ? "Correct"
                : `Expected: ${question.answer}`}
            </p>
          </li>
        ))}
      </ol>
    </div>
  );
}
