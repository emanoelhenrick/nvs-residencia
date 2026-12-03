import { ISlaView, ITicket, IUser } from '../models';
import { isStaff } from './role';
import { isActive } from './ticket';

/** O que o usuário pode fazer sobre um chamado (o escopo de visão já é filtrado pela API). */
export interface ICaps {
  attendant: boolean;
  comment: boolean;
  reassess: boolean;
  cancel: boolean;
  resolve: boolean;
  wait: boolean;
  reopen: boolean;
  continue: boolean;
  sendInfo: boolean;
  resume: boolean;
  attachLaudo: boolean;
  escalate: boolean;
  /** Confirmar o encerramento de um chamado RESOLVED. */
  close: boolean;
  /** Reavaliar severidade/urgência (recalcula a prioridade pela matriz). */
  priority: boolean;
}

const NONE: ICaps = {
  close: false,
  priority: false,
  attendant: false,
  comment: false,
  reassess: false,
  cancel: false,
  resolve: false,
  wait: false,
  reopen: false,
  continue: false,
  sendInfo: false,
  resume: false,
  attachLaudo: false,
  escalate: false,
};

export function capsFor(t: ITicket, u: IUser | null, sla: ISlaView): ICaps {
  if (!u || t.kind !== 'chamado') return NONE;
  const staff = isStaff(u.role);
  const requester = u.role === 'REQUESTER';
  const supplier = u.role === 'SUPPLIER';
  const s = t.status;
  const active = isActive(s);
  const owner = requester && !!t.requester.id && t.requester.id === u.id;
  return {
    attendant: staff || supplier,
    comment: s !== 'CLOSED' && s !== 'CANCELLED',
    reassess: (requester || staff) && active && s !== 'OPEN',
    // A API só cancela antes do atendimento começar.
    cancel: staff && (s === 'OPEN' || s === 'IN_TRIAGE'),
    resolve: (staff || supplier) && s === 'IN_PROGRESS',
    wait: staff && s === 'IN_PROGRESS',
    reopen: (requester || staff) && s === 'RESOLVED',
    continue: staff && s === 'REOPENED',
    sendInfo: (requester || staff) && s === 'WAITING_REQUESTER',
    resume: (supplier || staff) && s === 'WAITING_THIRD_PARTY',
    attachLaudo: (supplier || staff) && s === 'WAITING_THIRD_PARTY',
    // Escalonamento manual pode ocorrer a qualquer momento; o banner só o sugere em atenção/violação.
    escalate: staff && active && s !== 'OPEN',
    close: s === 'RESOLVED' && (owner || staff),
    priority:
      (u.role === 'TRIAGE_AGENT' || u.role === 'LEADER') && active && !!t.severity && s !== 'OPEN',
  };
}
