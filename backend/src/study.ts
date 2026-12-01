import type { SessionStudy } from "./domain.js";

export const MIN_SESSION_MINUTES = 5;
export const MAX_MATERIAL_BYTES = 64 * 1024;
export const MAX_MATERIAL_CHARACTERS = 50000;

export interface QuizQuestion {
  prompt: string;
  answer: string;
  source: string;
}

// A small, reproducible recall exercise drawn only from the uploaded text.
// No external model, invented facts, or network upload is needed to make it.
export function materialQuiz(text: string): QuizQuestion[] {
  const seen = new Set<string>();
  const candidates: QuizQuestion[] = [];
  const ignored = new Set(
    "about after again before being between could every first from have into more most other should some than that their there these they this through under using very what when where which while with would your".split(
      " "
    )
  );
  for (const part of text.split(/(?<=[.!?])\s+|[\r\n]+/u)) {
    const source = part.replace(/\s+/g, " ").trim();
    const words = [...source.matchAll(/\p{L}[\p{L}\p{N}'’-]*/gu)];
    if (source.length > 400 || words.length < 6) continue;
    const word = words
      .filter(
        ([value]) =>
          value.length >= 4 &&
          value.length <= 40 &&
          !ignored.has(value.toLowerCase()) &&
          !seen.has(value.toLowerCase())
      )
      .sort((a, b) => b[0].length - a[0].length)[0];
    if (!word) continue;
    seen.add(word[0].toLowerCase());
    candidates.push({
      prompt: source.slice(0, word.index) + "______" + source.slice(word.index! + word[0].length),
      answer: word[0],
      source,
    });
  }
  if (candidates.length <= 3) return candidates;
  return [
    candidates[0],
    candidates[Math.floor(candidates.length / 2)],
    candidates[candidates.length - 1],
  ];
}

export function correctAnswer(answer: string, expected: string) {
  return answer.trim().normalize("NFKC").toLowerCase() === expected.normalize("NFKC").toLowerCase();
}

export function validateSessionStudy(value: unknown): SessionStudy {
  const fail = (message: string): never => {
    throw new Error(message);
  };
  if (!value || typeof value !== "object" || Array.isArray(value))
    return fail("Invalid session study notes.");
  const input = value as Record<string, unknown>;
  if (
    typeof input.lesson !== "string" ||
    input.lesson.length > 120 ||
    typeof input.notes !== "string" ||
    input.notes.length > 5000
  )
    return fail("Lesson must be at most 120 characters and study notes at most 5000.");
  const study: SessionStudy = { lesson: input.lesson, notes: input.notes };
  if (input.material !== undefined) {
    const material = input.material as Record<string, unknown> | null;
    if (
      !material ||
      typeof material.name !== "string" ||
      !material.name.trim() ||
      material.name.length > 255 ||
      typeof material.text !== "string" ||
      !material.text.trim() ||
      material.text.length > MAX_MATERIAL_CHARACTERS ||
      new TextEncoder().encode(material.text).byteLength > MAX_MATERIAL_BYTES
    )
      return fail(
        "Study material needs a file name and readable text up to 50,000 characters / 64 KB."
      );
    if (!materialQuiz(material.text).length)
      return fail(
        "Choose material with at least one complete sentence of six or more words for a quiz."
      );
    study.material = { name: material.name, text: material.text };
  }
  if (input.quizAnswers !== undefined) {
    const questions = study.material ? materialQuiz(study.material.text) : [];
    if (
      !questions.length ||
      !Array.isArray(input.quizAnswers) ||
      input.quizAnswers.length !== questions.length ||
      !input.quizAnswers.every((answer) => typeof answer === "string" && answer.length <= 120)
    )
      return fail("Quiz answers must match the uploaded study material.");
    study.quizAnswers = input.quizAnswers as string[];
  }
  return study;
}
