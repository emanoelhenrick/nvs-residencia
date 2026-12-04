import { IPickedFile } from './picked-file.model';
import { Severity, TicketScope, UrgencyLevel, WaitKind } from './ticket-enums.model';

export interface INewTicket {
  category: string;
  title: string;
  description: string;
  impact: string;
  affectsOthers: boolean;
  errorCode: string;
  unitId?: string;
  evidence: IPickedFile | null;
}

export interface ITriagePayload {
  severity: Severity;
  urgency: string;
  urgencyLevel?: UrgencyLevel;
  scope: TicketScope;
  assigneeId: string;
  justification: string;
}

/** PUT /tickets/{id}/priority — reavaliação de severidade/urgência após a triagem. */
export interface IPriorityPayload {
  severity: Severity;
  urgency: UrgencyLevel;
  justification: string;
}

/** POST /tickets/{id}/escalate — sem equipe/responsável vira só registro no histórico. */
export interface IEscalatePayload {
  text: string;
  teamId?: number | null;
  assigneeId?: string | null;
}

export interface ILinkChildrenPayload {
  childIds: string[];
  justification: string;
}

export interface IOutbreakSuggestion {
  outbreak: boolean;
  minTickets: number;
  windowMinutes: number;
  category: string | null;
  unitId: string | null;
  ticketIds: string[];
}

export interface ITextPayload {
  text: string;
}

export interface ICommentPayload extends ITextPayload {
  evidence?: IPickedFile | null;
}

export interface IEvidencePayload extends IPickedFile {
  kind: 'laudo' | 'complementar';
}

export interface IWaitPayload {
  kind: WaitKind;
  reason: string;
  supplierId?: string;
}

export interface ILinkIncidentPayload {
  childIds: string[];
  parentId: string;
  justification: string;
}

export interface IDiscardIncidentPayload {
  childIds: string[];
  justification: string;
}

export interface ILinkIncidentResponse {
  parentId: string;
}
