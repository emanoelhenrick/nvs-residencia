import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { ROLE_LABEL } from '../../../../../constants/role.constants';
import { ToastService } from '../../../../../core/ui/toast.service';
import { ITeam, ITicket, IUser } from '../../../../../models';
import { ConfigService } from '../../../../../services/config.service';
import { TicketsService } from '../../../../../services/tickets.service';
import { UsersService } from '../../../../../services/users.service';
import { JustificationModal } from '../../../../../shared/justification-modal/justification-modal';
import { errorMessage } from '../../../../../utils/http';
import { slaView } from '../../../../../utils/sla';

/**
 * Escalonamento: com equipe e/ou responsável o chamado é reatribuído pela API;
 * sem nenhum dos dois, apenas a decisão da revisão fica registrada no histórico.
 */
@Component({
  selector: 'app-escalation-modal',
  imports: [JustificationModal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-justification-modal
    title="Escalonar / revisar escalonamento"
    intro="Escolha a equipe ou o responsável que deve assumir. Deixe em branco para só registrar a decisão. Severidade e prioridade não mudam."
    label="Decisão / motivo do escalonamento"
    placeholder="Informe o que foi avaliado e por que escalonar"
    [confirmText]="target() ? 'Escalonar' : 'Registrar revisão'"
    lockedLabel="SLA atual"
    [lockedValue]="current()"
    (confirmed)="confirm($event)"
    (closed)="closed.emit()"
  >
    <div class="grid-2">
      <div class="field">
        <label class="label" for="escTeam">Equipe</label>
        <select id="escTeam" class="select" [value]="teamId()" (change)="teamId.set($any($event.target).value)">
          <option value="">Manter equipe atual</option>
          @for (t of teams(); track t.id) {
            <option [value]="t.id">{{ t.name }}{{ t.level ? ' · ' + t.level : '' }}</option>
          }
        </select>
      </div>
      <div class="field">
        <label class="label" for="escUser">Responsável</label>
        <select id="escUser" class="select" [value]="assigneeId()" (change)="assigneeId.set($any($event.target).value)">
          <option value="">{{ teamId() ? 'Fila da equipe' : 'Manter responsável atual' }}</option>
          @for (u of users(); track u.id) {
            <option [value]="u.id">{{ u.name }} · {{ roleLabel[u.role] }}</option>
          }
        </select>
      </div>
    </div>
  </app-justification-modal>`,
})
export class EscalationModal implements OnInit {
  private readonly _ticketsService = inject(TicketsService);
  private readonly _configService = inject(ConfigService);
  private readonly _usersService = inject(UsersService);
  private readonly _toastService = inject(ToastService);

  readonly ticket = input.required<ITicket>();
  readonly now = input.required<number>();
  readonly done = output<void>();
  readonly closed = output<void>();
  private readonly _busy = signal(false);

  protected readonly roleLabel = ROLE_LABEL;
  protected readonly teams = signal<ITeam[]>([]);
  protected readonly users = signal<IUser[]>([]);
  protected readonly teamId = signal('');
  protected readonly assigneeId = signal('');
  protected readonly target = computed(() => !!this.teamId() || !!this.assigneeId());

  protected readonly current = computed(() => slaView(this.ticket(), this.now()).label);

  ngOnInit(): void {
    this._configService.teams().subscribe({
      next: (list) => this.teams.set(list),
      error: () => this.teams.set([]),
    });
    this._usersService.list({ assignable: true }).subscribe({
      next: (list) => this.users.set(list.filter((u) => u.role !== 'SUPPLIER')),
      error: () => this.users.set([]),
    });
  }

  protected confirm(text: string): void {
    if (this._busy()) return;
    this._busy.set(true);
    const teamId = this.teamId() ? Number(this.teamId()) : null;
    const assigneeId = this.assigneeId() || null;
    this._ticketsService
      .reviewEscalation(this.ticket().id, { text, teamId, assigneeId })
      .subscribe({
        next: () => {
          this._busy.set(false);
          this._toastService.show(
            teamId || assigneeId ? 'Chamado escalonado.' : 'Revisão de escalonamento registrada.',
          );
          this.done.emit();
        },
        error: (err) => {
          this._busy.set(false);
          this._toastService.show(errorMessage(err, 'Não foi possível escalonar o chamado.'), 'error');
        },
      });
  }
}
