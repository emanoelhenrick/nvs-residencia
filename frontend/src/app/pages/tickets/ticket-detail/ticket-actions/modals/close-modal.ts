import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { SessionStore } from '../../../../../core/session/session.store';
import { ToastService } from '../../../../../core/ui/toast.service';
import { ITicket } from '../../../../../models';
import { TicketsService } from '../../../../../services/tickets.service';
import { JustificationModal } from '../../../../../shared/justification-modal/justification-modal';
import { errorMessage } from '../../../../../utils/http';

/**
 * Encerramento de um chamado RESOLVED. O solicitante confirma sem justificativa;
 * a equipe precisa justificar quando o SLA foi violado (a violação fica registrada).
 */
@Component({
  selector: 'app-close-modal',
  imports: [JustificationModal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-justification-modal
    title="Encerrar chamado"
    [intro]="intro()"
    [label]="needsReason() ? 'Justificativa (SLA violado)' : 'Comentário (opcional)'"
    placeholder="Registre a confirmação ou observações finais"
    confirmText="Encerrar chamado"
    [minLength]="needsReason() ? 10 : 0"
    (confirmed)="confirm($event)"
    (closed)="closed.emit()"
  />`,
})
export class CloseModal {
  private readonly _ticketsService = inject(TicketsService);
  private readonly _toastService = inject(ToastService);
  private readonly _session = inject(SessionStore);

  readonly ticket = input.required<ITicket>();
  readonly done = output<void>();
  readonly closed = output<void>();
  private readonly _busy = signal(false);

  protected readonly needsReason = computed(
    () => this._session.role() !== 'REQUESTER' && !!this.ticket().sla.violatedAt,
  );
  protected readonly intro = computed(() =>
    this.needsReason()
      ? 'O prazo de solução foi ultrapassado. Justifique o encerramento; a violação ficará registrada no relatório de SLA.'
      : 'Confirme que o problema foi resolvido. Solução, evidências e histórico ficam preservados.',
  );

  protected confirm(text: string): void {
    if (this._busy()) return;
    this._busy.set(true);
    this._ticketsService.close(this.ticket().id, text).subscribe({
      next: () => {
        this._busy.set(false);
        this._toastService.show('Chamado encerrado.');
        this.done.emit();
      },
      error: (err) => {
        this._busy.set(false);
        this._toastService.show(errorMessage(err, 'Não foi possível encerrar o chamado.'), 'error');
      },
    });
  }
}
