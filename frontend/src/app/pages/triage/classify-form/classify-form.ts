import { ChangeDetectionStrategy, Component, OnInit, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ROLE_LABEL } from '../../../constants/role.constants';
import {
  SLA_PARAMS,
  URGENCY_LABEL,
  URGENCY_LEVELS,
  priorityFor,
} from '../../../constants/sla.constants';
import { SEVERITY_LABEL } from '../../../constants/ticket.constants';
import { RulesStore } from '../../../core/rules/rules.store';
import { ToastService } from '../../../core/ui/toast.service';
import { IUnit, ITicket, IUser, Severity, TicketScope, UrgencyLevel } from '../../../models';
import { TicketsService } from '../../../services/tickets.service';
import { UsersService } from '../../../services/users.service';
import { Icon } from '../../../shared/icon/icon';
import { errorMessage } from '../../../utils/http';
import { unitLabel } from '../../../utils/unit';
import { ClassifySummary } from './classify-summary/classify-summary';

type ClassifyField = 'severity' | 'urgencyLevel' | 'urgency' | 'assigneeId' | 'justification';

@Component({
  selector: 'app-classify-form',
  imports: [ReactiveFormsModule, Icon, ClassifySummary],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './classify-form.html',
})
export class ClassifyForm implements OnInit {
  private readonly _formBuilder = inject(FormBuilder);
  private readonly _ticketsService = inject(TicketsService);
  private readonly _usersService = inject(UsersService);
  private readonly _toastService = inject(ToastService);
  private readonly _rules = inject(RulesStore);

  readonly ticket = input.required<ITicket>();
  readonly units = input.required<IUnit[]>();
  readonly saved = output<string>();
  readonly changed = output<void>();

  protected readonly users = signal<IUser[]>([]);
  protected readonly severities = Object.keys(SEVERITY_LABEL) as Severity[];
  protected readonly sevLabel = SEVERITY_LABEL;
  protected readonly submitted = signal(false);
  protected readonly busy = signal(false);

  protected readonly urgencyLevels = URGENCY_LEVELS;
  protected readonly urgencyLabel = URGENCY_LABEL;

  protected readonly form = this._formBuilder.nonNullable.group({
    severity: ['' as Severity | '', Validators.required],
    urgencyLevel: ['' as UrgencyLevel | '', Validators.required],
    urgency: ['', [Validators.required, Validators.minLength(10)]],
    scope: ['este' as TicketScope],
    assigneeId: ['', Validators.required],
    justification: ['', [Validators.required, Validators.minLength(10)]],
  });

  protected readonly assignees = computed(() =>
    this.users().map((u) => ({
      id: u.id,
      label: u.supplier ? `${u.supplier} · Fornecedor (${u.name})` : `${u.name} · ${ROLE_LABEL[u.role]}`,
    })),
  );
  protected readonly unit = computed(() => unitLabel(this.units(), this.ticket().unitId));

  private readonly _formValue = toSignal(this.form.valueChanges, { initialValue: this.form.value });
  /** Prévia da prioridade pela matriz configurada (o servidor recalcula ao salvar). */
  protected readonly preview = computed(() => {
    this._rules.version();
    const { severity, urgencyLevel } = this._formValue();
    if (!severity || !urgencyLevel) return null;
    const priority = priorityFor(severity, urgencyLevel);
    return { priority, ...SLA_PARAMS[priority] };
  });

  constructor() {
    effect(() => {
      const t = this.ticket();
      untracked(() => {
        this.submitted.set(false);
        this.form.reset({
          severity: t.severity ?? '',
          urgencyLevel: t.urgencyLevel ?? '',
          urgency: t.urgency ?? '',
          scope: t.scope ?? 'este',
          assigneeId: '',
          justification: '',
        });
      });
    });
  }

  ngOnInit(): void {
    this._usersService.list({ assignable: true }).subscribe({
      next: (list) => this.users.set(list),
      error: () => this._toastService.show('Não foi possível carregar os responsáveis.', 'error'),
    });
  }

  protected bad(name: ClassifyField): boolean {
    return this.submitted() && this.form.controls[name].invalid;
  }

  protected startTriage(): void {
    this._ticketsService.startTriage(this.ticket().id).subscribe({
      next: () => {
        this._toastService.show(`${this.ticket().id} em triagem.`, 'info');
        this.changed.emit();
      },
      error: (err) => this._toastService.show(errorMessage(err, 'Não foi possível iniciar a triagem.'), 'error'),
    });
  }

  protected submit(): void {
    this.submitted.set(true);
    if (this.form.invalid || this.busy()) return;

    const v = this.form.getRawValue();
    this.busy.set(true);
    this._ticketsService
      .triage(this.ticket().id, {
        severity: v.severity as Severity,
        urgencyLevel: v.urgencyLevel as UrgencyLevel,
        urgency: v.urgency.trim(),
        scope: v.scope,
        assigneeId: v.assigneeId,
        justification: v.justification.trim(),
      })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this._toastService.show(`${this.ticket().id} classificado e atribuído. SLA em contagem.`);
          this.saved.emit(this.ticket().id);
        },
        error: (err) => {
          this.busy.set(false);
          this._toastService.show(errorMessage(err, 'Erro ao classificar o chamado.'), 'error');
        },
      });
  }
}
