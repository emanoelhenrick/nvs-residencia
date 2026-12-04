import { Priority, Severity, UrgencyLevel } from '../models';

export interface ISlaParam {
  tmr: number;
  tms: number;
  coverage: string;
}

/**
 * Valores padrão. Ao entrar no sistema o RulesStore sobrescreve estes objetos com o que
 * está em /config/sla-policies, /config/priority-matrix e /config/outbreak — por isso são
 * mutáveis e as telas leem sempre daqui.
 */
export const SLA_PARAMS: Record<Priority, ISlaParam> = {
  P1: { tmr: 15, tms: 120, coverage: '24/7' },
  P2: { tmr: 30, tms: 360, coverage: 'Horário Loja–CD' },
  P3: { tmr: 120, tms: 1440, coverage: 'Comercial · Seg–Sáb' },
  P4: { tmr: 240, tms: 4320, coverage: 'Administrativo · Seg–Sex' },
};

export const PRIORITIES = Object.keys(SLA_PARAMS) as Priority[];
export const SEVERITIES: Severity[] = ['S1', 'S2', 'S3', 'S4'];
export const URGENCY_LEVELS: UrgencyLevel[] = ['HIGH', 'MEDIUM', 'LOW'];
export const URGENCY_LABEL: Record<UrgencyLevel, string> = {
  HIGH: 'Alta',
  MEDIUM: 'Média',
  LOW: 'Baixa',
};

/** Matriz severidade × urgência → prioridade. */
export const PRIORITY_MATRIX: Record<Severity, Record<UrgencyLevel, Priority>> = {
  S1: { HIGH: 'P1', MEDIUM: 'P1', LOW: 'P2' },
  S2: { HIGH: 'P1', MEDIUM: 'P2', LOW: 'P3' },
  S3: { HIGH: 'P2', MEDIUM: 'P3', LOW: 'P4' },
  S4: { HIGH: 'P3', MEDIUM: 'P4', LOW: 'P4' },
};

export const priorityFor = (severity: Severity, urgency: UrgencyLevel): Priority =>
  PRIORITY_MATRIX[severity][urgency];

/** Regra de surto: `minTickets` chamados da mesma categoria/unidade em `windowMin` minutos. */
export const OUTBREAK_RULE = { minTickets: 3, windowMin: 15 };

export const ATTENTION_PCT = 80;
