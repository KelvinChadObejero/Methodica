import { test } from "node:test";
import assert from "node:assert/strict";
import { materialQuiz, correctAnswer, validateSessionStudy } from "../../backend/src/study";
import {
  canFinishRun,
  canSkipRunBlock,
  canStartRun,
  newRun,
  recoverRun,
  tick,
  toggleRun,
} from "../src/lib/timer";
import { validateImportWorkspace } from "../../backend/src/workspace-import";
import { DeviceWorkspace } from "../src/lib/device-workspace";
import { initialWorkspace, studyTypes } from "../../backend/src/seed";

const text =
  "Photosynthesis converts sunlight into chemical energy in plants. Chlorophyll absorbs the light that powers this process. Mitochondria release energy through cellular respiration in cells. The nucleus stores genetic instructions within the cell.";
const study = {
  lesson: "Cell biology",
  notes: "Compare the energy processes.",
  material: { name: "biology.txt", text },
};

test("quiz questions come from uploaded material and answers remain reproducible", () => {
  const questions = materialQuiz(text);
  assert.equal(questions.length, 3);
  assert.deepEqual(materialQuiz(text), questions);
  for (const question of questions) {
    assert(text.includes(question.source));
    assert.equal(question.prompt.replace("______", question.answer), question.source);
    assert(correctAnswer(` ${question.answer.toUpperCase()} `, question.answer));
    assert(!correctAnswer("", question.answer));
  }
  assert.deepEqual(materialQuiz(""), []);
  assert.deepEqual(materialQuiz("Title only"), []);
  assert.throws(
    () => validateSessionStudy({ ...study, material: { name: "empty.txt", text: "Title only" } }),
    /complete sentence/
  );
  assert.throws(
    () => validateSessionStudy({ lesson: "", notes: "", quizAnswers: ["invented"] }),
    /match/
  );
  assert.throws(() => validateSessionStudy({ ...study, notes: "x".repeat(5001) }), /5000/);
  assert.throws(
    () =>
      validateSessionStudy({ ...study, material: { name: "large.txt", text: text.repeat(1000) } }),
    /64 KB/
  );
  assert.deepEqual(validateSessionStudy({ lesson: "", notes: "Notes without an upload" }), {
    lesson: "",
    notes: "Notes without an upload",
  });
});

test("five-minute timer minimum counts active time and protects the remaining time on skip", () => {
  const flow = {
    id: "minimum",
    title: "Study",
    tag: "Biology",
    totalMinutes: 6,
    blocks: [
      { id: "a", title: "First", type: "focus" as const, durationMinutes: 3 },
      { id: "b", title: "Second", type: "recall" as const, durationMinutes: 3 },
    ],
  };
  const run = toggleRun(newRun(flow), 1000000);
  assert(canStartRun(run));
  assert(!canStartRun(newRun({ ...flow, blocks: [flow.blocks[0]] })));
  assert(!canFinishRun(run, 1000000 + 299999));
  assert(canFinishRun(run, 1000000 + 300000));
  const paused = toggleRun(tick(run, 1000000 + 1000), 1000000 + 1000);
  assert(!canFinishRun(paused, 1000000 + 600000));
  assert(!canSkipRunBlock(run, 1000000 + 119999));
  assert(canSkipRunBlock(run, 1000000 + 120000));
});

test("notes, uploaded material, quiz drafts and results survive recovery, save and backup import", () => {
  const workspace = initialWorkspace();
  const run = { ...newRun(workspace.flows[0]), study, quizDraft: ["draft answer"] };
  assert.deepEqual(recoverRun(JSON.parse(JSON.stringify(run)))?.study, study);
  assert.deepEqual(recoverRun(run)?.quizDraft, ["draft answer"]);
  assert.equal(recoverRun({ ...run, study: { ...study, quizAnswers: ["bad-length"] } }), null);
  const values = new Map<string, string>();
  const store = new DeviceWorkspace({
    getItem: (key) => values.get(key) || null,
    setItem: (key, value) => {
      values.set(key, value);
    },
  });
  store.initialize({ workspace, studyTypes });
  const completedStudy = {
    ...study,
    quizAnswers: materialQuiz(text).map((question) => question.answer),
  };
  const input = {
    id: "study-session",
    flowId: run.flow.id,
    flowTitle: run.flow.title,
    flowTag: run.flow.tag,
    subject: run.flow.tag,
    startedAt: new Date(Date.now() - 360000).toISOString(),
    durationMinutes: 5,
    focusMinutes: 5,
    status: "stopped" as const,
    study: completedStudy,
  };
  store.saveSession(input);
  assert.deepEqual(store.read().workspace.sessions[0].study, completedStudy);
  assert.deepEqual(
    validateImportWorkspace(store.read().workspace).sessions[0].study,
    completedStudy
  );
  assert.throws(
    () => store.saveSession({ ...input, study: { ...completedStudy, notes: "Changed" } }),
    /already belongs/
  );
});
