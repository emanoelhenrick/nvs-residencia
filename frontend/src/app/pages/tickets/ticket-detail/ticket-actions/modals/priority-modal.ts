import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import {
  SEVERITIES,
  SLA_PARAMS,
  URGENCY_LABEL,
  URGENCY_LEVELS,
  priorityFor,
} from '../../../../../constants/sla.constants';
import { SEVERITY_LABEL } from '../../../../../constants/ticket.constants';
import { RulesStore } from '../../../../../core/rules/rules.store';
import { ToastService } from '../../../../../core/ui/toast.service';
import { ITicket, Severity, UrgencyLevel } from '../../../../../models';
import { TicketsService } from '../../../../../services/tickets.service';
import { JustificationModal } from '../../../../../shared/justification-modal/justification-modal';
import { errorMessage } from '../../../../../utils/http';

/** Reavaliação de severidade/urgência após a triagem; a prioridade sai da matriz configurada. */
@Component({
  selector: 'app-priority-modal',
  imports: [JustificationModal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-justification-modal
    title="Reavaliar prioridade"
    intro="A nova prioridade é calculada pela matriz severidade × urgência. Os prazos de SLA passam a seguir a nova prioridade; o tempo já consumido é mantido."
    label="Justificativa da reavaliação"
    placeholder="Explique o que mudou no impacto ou na urgência"
    confirmText="Salvar nova prioridade"
    lockedLabel="Prioridade"
    [lockedValue]="preview()"
    [blocked]="unchanged() ? 'Severidade e urgência iguais às atuais.' : ''"
    (confirmed)="confirm($event)"
    (closed)="closed.emit()"
  >
    <div class="grid-2">
      <div class="field">
        <label class="label" for="prSev">Severidade *</label>
        <select id="prSev" class="select" [value]="severity()" (change)="severity.set($any($event.target).value)">
          @for (s of severities; track s) {
            <option [value]="s">{{ sevLabel[s] }}</option>
          }
        </select>
      </div>
      <div class="field">
        <label class="label" for="prUrg">Urgência *</label>
        <select id="prUrg" class="select" [value]="urgency()" (change)="urgency.set($any($event.target).value)">
          @for (u of urgencies; track u) {
            <option [value]="u">{{ urgLabel[u] }}</option>
          }
        </select>
      </div>
    </div>
  </app-justification-modal>`,
})
export class PriorityModal implements OnInit {
  private readonly _ticketsService = inject(TicketsService);
  private readonly _toastService = inject(ToastService);
  private readonly _rules = inject(RulesStore);

  readonly ticket = input.required<ITicket>();
  readonly done = output<void>();
  readonly closed = output<void>();
  private readonly _busy = signal(false);

  protected readonly severities = SEVERITIES;
  protected readonly urgencies = URGENCY_LEVELS;
  protected readonly sevLabel = SEVERITY_LABEL;
  protected readonly urgLabel = URGENCY_LABEL;

  protected readonly severity = signal<Severity>('S3');
  protected readonly urgency = signal<UrgencyLevel>('MEDIUM');

  ngOnInit(): void {
    // Valores iniciais = classificação atual do chamado.
    const t = this.ticket();
    if (t.severity) this.severity.set(t.severity);
    if (t.urgencyLevel) this.urgency.set(t.urgencyLevel);
  }

  protected readonly unchanged = computed(
    () =>
      this.severity() === this.ticket().severity &&
      this.urgency() === (this.ticket().urgencyLevel ?? 'MEDIUM'),
  );

  protected readonly preview = computed(() => {
    this._rules.version();
    const p = priorityFor(this.severity(), this.urgency());
    const sla = SLA_PARAMS[p];
    const before = this.ticket().priority ?? '—';
    return `${before} → ${p} · TMR ${sla.tmr} min · TMS ${sla.tms} min`;
  });

  protected confirm(text: string): void {
    if (this._busy() || this.unchanged()) return;
    this._busy.set(true);
    this._ticketsService
      .updatePriority(this.ticket().id, {
        severity: this.severity(),
        urgency: this.urgency(),
        justification: text,
      })
      .subscribe({
        next: (t) => {
          this._busy.set(false);
          this._toastService.show(`Prioridade atualizada para ${t.priority}.`);
          this.done.emit();
        },
        error: (err) => {
          this._busy.set(false);
          this._toastService.show(errorMessage(err, 'Não foi possível reavaliar a prioridade.'), 'error');
        },
      });
  }
}
