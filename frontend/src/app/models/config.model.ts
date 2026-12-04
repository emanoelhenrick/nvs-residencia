import { Priority, Severity, UrgencyLevel } from './ticket-enums.model';

/** Formatos de /config/*, /metrics/sla e cadastros de apoio. */
export interface IMatrixCell {
  severity: Severity;
  urgency: UrgencyLevel;
  priority: Priority;
}

export interface IPriorityMatrix {
  cells: IMatrixCell[];
  updatedAt?: string | null;
  updatedBy?: string | null;
}

export interface ISlaPolicy {
  priority: Priority;
  tmrMinutes: number;
  tmsMinutes: number;
  coverage?: string;
}

export interface ISlaPolicies {
  policies: ISlaPolicy[];
  updatedAt?: string | null;
  updatedBy?: string | null;
}

export interface IOutbreakConfig {
  minTickets: number;
  windowMinutes: number;
  updatedAt?: string | null;
  updatedBy?: string | null;
}

export interface ITeam {
  id: number;
  name: string;
  level: string;
}

export interface ISlaDimension {
  dimension: string;
  value: string;
  ticketCount: number;
  tmrMeasuredCount: number;
  tmrCompliantCount: number;
  tmrViolationCount: number;
  tmrCompliancePercent: number;
  tmsMeasuredCount: number;
  tmsCompliantCount: number;
  tmsViolationCount: number;
  tmsCompliancePercent: number;
  avgTmrMinutes: number | null;
  avgTmsMinutes: number | null;
}

export interface ISlaMetrics {
  from: string;
  to: string;
  priority: string | null;
  team: string | null;
  overall: ISlaDimension;
  byPriority: ISlaDimension[];
  byTeam: ISlaDimension[];
}

export interface ISlaMetricsQuery {
  priority?: string;
  team?: string;
  from?: string;
  to?: string;
}
