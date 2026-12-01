// The frontend imports these types only. Keep the HTTP contract in one place.
export interface StudyBlock {
  id: string;
  title: string;
  type: "focus" | "break" | "review" | "recall";
  durationMinutes: number;
  studyTypeId?: string;
}

export interface StudyFlow {
  id: string;
  title: string;
  tag: string;
  blocks: StudyBlock[];
  totalMinutes: number;
  sourceTemplateId?: string;
}

export interface StudyFlowTemplate extends StudyFlow {
  author: string;
}

export interface StudyType {
  id: string;
  title: string;
  type: StudyBlock["type"];
  description: string;
  instructions: string;
  suggestedMinutes: number;
  sources?: { title: string; url: string }[];
  evidenceNote?: string;
}

export interface ReflectionEntry {
  sessionTitle: string;
  sessionSubtitle: string;
  comprehension: number;
  fatigue: number;
  notes: string;
}

export interface BlockExecution {
  blockId: string;
  elapsedMs: number;
  outcome: "not-started" | "running" | "completed" | "skipped" | "stopped";
}
export interface SessionExecution {
  version: 1;
  blocks: BlockExecution[];
  events: {
    blockId: string;
    type: "started" | "completed" | "skipped" | "stopped";
    atMs: number;
  }[];
}

export interface SessionLog {
  id: string;
  flowId: string;
  flowTitle: string;
  flowTag: string;
  startedAt: string;
  durationMinutes: number;
  focusMinutes: number;
  subject: string;
  status: "completed" | "stopped";
  timingSource?: "legacy-estimate";
  // The planned blocks at session start; absent on older records.
  blocks?: StudyBlock[];
  execution?: SessionExecution;
  study?: SessionStudy;
  hasReflection: boolean;
  reflection?: ReflectionEntry;
}

export interface SessionStudy {
  lesson: string;
  notes: string;
  material?: { name: string; text: string };
  quizAnswers?: string[];
}

export interface Workspace {
  version: 1;
  flows: StudyFlow[];
  sessions: SessionLog[];
  templates: StudyFlowTemplate[];
}
