import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { ToastService } from '../../../../../core/ui/toast.service';
import { ITicket } from '../../../../../models';
import { TicketsService } from '../../../../../services/tickets.service';
import { JustificationModal } from '../../../../../shared/justification-modal/justification-modal';
import { fmtDateTime } from '../../../../../utils/dates';
import { errorMessage } from '../../../../../utils/http';
import { isActive } from '../../../../../utils/ticket';

/** Vincula chamados ainda soltos (mesma categoria e unidade) a um incidente pai existente. */
@Component({
  selector: 'app-link-children-modal',
  imports: [JustificationModal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-justification-modal
    title="Vincular chamados ao incidente"
    intro="Só aparecem chamados ativos, ainda sem incidente pai, da mesma categoria e unidade. Status, severidade e prioridade dos filhos não mudam."
    label="Justificativa do vínculo"
    placeholder="Explique por que estes chamados têm a mesma causa"
    confirmText="Vincular selecionados"
    [blocked]="blocked()"
    (confirmed)="confirm($event)"
    (closed)="closed.emit()"
  >
    <div class="stack-sm" style="margin-bottom: 14px; max-height: 260px; overflow: auto">
      @for (c of candidates(); track c.id) {
        <label class="check">
          <input type="checkbox" [checked]="chosen().has(c.id)" (change)="toggle(c.id)" />
          <strong>{{ c.id }}</strong> · {{ c.title }} · {{ when(c.openedAt) }}
        </label>
      } @empty {
        <p class="muted">{{ loaded() ? 'Nenhum chamado elegível.' : 'Carregando chamados…' }}</p>
      }
    </div>
  </app-justification-modal>`,
})
export class LinkChildrenModal implements OnInit {
  private readonly _ticketsService = inject(TicketsService);
  private readonly _toastService = inject(ToastService);

  readonly parent = input.required<ITicket>();
  readonly done = output<void>();
  readonly closed = output<void>();

  protected readonly when = fmtDateTime;
  protected readonly candidates = signal<ITicket[]>([]);
  protected readonly loaded = signal(false);
  protected readonly chosen = signal<Set<string>>(new Set());
  private readonly _busy = signal(false);

  protected readonly blocked = computed(() =>
    this.loaded() && !this.candidates().length
      ? 'Não há chamados elegíveis para vincular.'
      : this.chosen().size
        ? ''
        : 'Selecione ao menos um chamado.',
  );

  ngOnInit(): void {
    const p = this.parent();
    this._ticketsService.list({ kind: 'chamado', category: p.category, unitId: p.unitId }).subscribe({
      next: (list) => {
        this.candidates.set(
          list
            .filter((t) => t.kind === 'chamado' && !t.parentId && isActive(t.status))
            .sort((a, b) => a.openedAt.localeCompare(b.openedAt)),
        );
        this.loaded.set(true);
      },
      error: () => this.loaded.set(true),
    });
  }

  protected toggle(id: string): void {
    this.chosen.update((s) => {
      const next = new Set(s);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  protected confirm(justification: string): void {
    if (this._busy() || !this.chosen().size) return;
    this._busy.set(true);
    this._ticketsService
      .linkChildren(this.parent().id, { childIds: [...this.chosen()], justification })
      .subscribe({
        next: () => {
          this._busy.set(false);
          this._toastService.show(`${this.chosen().size} chamado(s) vinculado(s) a ${this.parent().id}.`);
          this.done.emit();
        },
        error: (err) => {
          this._busy.set(false);
          this._toastService.show(errorMessage(err, 'Não foi possível vincular os chamados.'), 'error');
        },
      });
  }
}
