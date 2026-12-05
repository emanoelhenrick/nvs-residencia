import { ChangeDetectionStrategy, Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { injectNow } from '../../core/clock/inject-interval';
import { RulesStore } from '../../core/rules/rules.store';
import { IOutbreakSuggestion, ITicket, IUnit } from '../../models';
import { Callout } from '../../shared/callout/callout';
import { TicketsService } from '../../services/tickets.service';
import { UnitsService } from '../../services/units.service';
import { EmptyState } from '../../shared/empty-state/empty-state';
import { PageHeader } from '../../shared/page-header/page-header';
import { fmtDateTime, toIso } from '../../utils/dates';
import { suggestGroups } from '../../utils/incident-groups';
import { ClassifyForm } from './classify-form/classify-form';
import { IncidentPanel } from './incident-panel/incident-panel';
import { TriageQueue } from './triage-queue/triage-queue';

@Component({
  selector: 'app-triage',
  imports: [PageHeader, EmptyState, Callout, TriageQueue, ClassifyForm, IncidentPanel],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './triage.html',
  styleUrl: './triage.scss',
})
export class Triage {
  private readonly _ticketsService = inject(TicketsService);
  private readonly _unitsService = inject(UnitsService);
  private readonly _rules = inject(RulesStore);

  protected readonly now = injectNow();
  protected readonly tickets = signal<ITicket[]>([]);
  protected readonly units = signal<IUnit[]>([]);
  protected readonly picked = signal<string | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal(false);

  /** Fila vinda de /triage/queue (OPEN/IN_TRIAGE, mais antigos primeiro). */
  private readonly _queue = signal<ITicket[] | null>(null);
  protected readonly outbreak = signal<IOutbreakSuggestion | null>(null);

  protected readonly stamp = computed(() => fmtDateTime(toIso(this.now())));
  protected readonly queue = computed(
    () =>
      this._queue() ??
      // Sem a fila do servidor, deriva da lista geral (mesma regra).
      this.tickets()
        .filter((t) => t.kind === 'chamado' && (t.status === 'OPEN' || t.status === 'IN_TRIAGE'))
        .sort((a, b) => a.openedAt.localeCompare(b.openedAt)),
  );
  protected readonly selected = computed<ITicket | null>(
    () => this.queue().find((t) => t.id === this.picked()) ?? this.queue()[0] ?? null,
  );
  protected readonly groups = computed(() => {
    this._rules.version();
    return suggestGroups(this.tickets());
  });

  constructor() {
    this._unitsService.list().subscribe({ next: (l) => this.units.set(l), error: () => {} });
    this.load();

    // Alerta de surto calculado pelo servidor para o chamado selecionado.
    effect(() => {
      const id = this.selected()?.id;
      untracked(() => {
        this.outbreak.set(null);
        if (!id) return;
        this._ticketsService.outbreakSuggestion(id).subscribe({
          next: (s) => this.outbreak.set(s.outbreak ? s : null),
          error: () => this.outbreak.set(null),
        });
      });
    });
  }

  /** Nova consulta à API depois de qualquer alteração (classificação, vínculo, descarte). */
  protected load(): void {
    forkJoin({
      list: this._ticketsService.list(),
      queue: this._ticketsService.triageQueue().pipe(catchError(() => of(null))),
    }).subscribe({
      next: ({ list, queue }) => {
        this.tickets.set(list);
        this._queue.set(queue);
        this.error.set(false);
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      },
    });
  }

  protected onSaved(): void {
    this.picked.set(null);
    this.load();
  }
}
