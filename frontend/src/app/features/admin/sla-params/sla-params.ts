import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import {
  PRIORITIES,
  SEVERITIES,
  URGENCY_LABEL,
  URGENCY_LEVELS,
} from '../../../constants/sla.constants';
import { SEVERITY_LABEL } from '../../../constants/ticket.constants';
import { RulesStore } from '../../../core/rules/rules.store';
import { SessionStore } from '../../../core/session/session.store';
import { ToastService } from '../../../core/ui/toast.service';
import {
  IMatrixCell,
  IOutbreakConfig,
  ISlaPolicy,
  Priority,
  Severity,
  UrgencyLevel,
} from '../../../models';
import { ConfigService } from '../../../services/config.service';
import { Callout } from '../../../shared/callout/callout';
import { fmtDateTime, fmtDur } from '../../../utils/dates';
import { errorMessage } from '../../../utils/http';

type Section = 'sla' | 'matrix' | 'outbreak';

/** Regras configuráveis: prazos por prioridade, matriz S × U e regra de surto. Líder edita. */
@Component({
  selector: 'app-sla-params',
  imports: [Callout],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './sla-params.html',
})
export class SlaParams implements OnInit {
  private readonly _config = inject(ConfigService);
  private readonly _rules = inject(RulesStore);
  private readonly _toast = inject(ToastService);
  private readonly _session = inject(SessionStore);

  protected readonly prios = PRIORITIES;
  protected readonly severities = SEVERITIES;
  protected readonly urgencies = URGENCY_LEVELS;
  protected readonly sevLabel = SEVERITY_LABEL;
  protected readonly urgLabel = URGENCY_LABEL;
  protected readonly dur = fmtDur;
  protected readonly when = fmtDateTime;

  protected readonly canEdit = computed(() => this._session.role() === 'LEADER');
  protected readonly loading = signal(true);
  protected readonly saving = signal<Section | null>(null);

  protected readonly policies = signal<ISlaPolicy[]>([]);
  protected readonly policiesMeta = signal<{ at?: string | null; by?: string | null }>({});
  protected readonly matrix = signal<IMatrixCell[]>([]);
  protected readonly matrixMeta = signal<{ at?: string | null; by?: string | null }>({});
  protected readonly outbreak = signal<IOutbreakConfig>({ minTickets: 3, windowMinutes: 15 });

  protected readonly policyError = computed(() => {
    for (const p of this.policies()) {
      if (!(p.tmrMinutes >= 1 && p.tmrMinutes <= 10080)) return `${p.priority}: TMR deve ficar entre 1 e 10080 min.`;
      if (!(p.tmsMinutes >= 1 && p.tmsMinutes <= 43200)) return `${p.priority}: TMS deve ficar entre 1 e 43200 min.`;
      if (p.tmsMinutes < p.tmrMinutes) return `${p.priority}: TMS não pode ser menor que o TMR.`;
    }
    return '';
  });

  protected readonly outbreakError = computed(() => {
    const o = this.outbreak();
    if (!(o.minTickets >= 2 && o.minTickets <= 50)) return 'Mínimo de chamados entre 2 e 50.';
    if (!(o.windowMinutes >= 1 && o.windowMinutes <= 1440)) return 'Janela entre 1 e 1440 minutos.';
    return '';
  });

  ngOnInit(): void {
    let pending = 3;
    const done = () => --pending === 0 && this.loading.set(false);
    this._config.slaPolicies().subscribe({
      next: (r) => {
        this.policies.set(r.policies.map((p) => ({ ...p })));
        this.policiesMeta.set({ at: r.updatedAt, by: r.updatedBy });
        done();
      },
      error: (e) => this._fail(e, done),
    });
    this._config.priorityMatrix().subscribe({
      next: (r) => {
        this.matrix.set(r.cells.map((c) => ({ ...c })));
        this.matrixMeta.set({ at: r.updatedAt, by: r.updatedBy });
        done();
      },
      error: (e) => this._fail(e, done),
    });
    this._config.outbreak().subscribe({
      next: (r) => {
        this.outbreak.set({ ...r });
        done();
      },
      error: (e) => this._fail(e, done),
    });
  }

  // ── edição ──

  protected setPolicy(priority: Priority, field: 'tmrMinutes' | 'tmsMinutes', raw: string): void {
    const value = Number(raw);
    this.policies.update((list) =>
      list.map((p) => (p.priority === priority ? { ...p, [field]: value } : p)),
    );
  }

  protected cell(severity: Severity, urgency: UrgencyLevel): Priority | '' {
    return this.matrix().find((c) => c.severity === severity && c.urgency === urgency)?.priority ?? '';
  }

  protected setCell(severity: Severity, urgency: UrgencyLevel, priority: string): void {
    this.matrix.update((cells) => {
      const rest = cells.filter((c) => !(c.severity === severity && c.urgency === urgency));
      return [...rest, { severity, urgency, priority: priority as Priority }];
    });
  }

  protected setOutbreak(field: 'minTickets' | 'windowMinutes', raw: string): void {
    this.outbreak.update((o) => ({ ...o, [field]: Number(raw) }));
  }

  // ── salvar ──

  protected saveSla(): void {
    if (this.policyError() || this.saving()) return;
    this.saving.set('sla');
    this._config.updateSlaPolicies({ policies: this.policies() }).subscribe({
      next: (r) => {
        this.policies.set(r.policies.map((p) => ({ ...p })));
        this.policiesMeta.set({ at: r.updatedAt, by: r.updatedBy });
        this._rules.applySla(r);
        this._ok('Prazos de SLA salvos. Valem para os prazos calculados a partir de agora.');
      },
      error: (e) => this._err(e, 'Não foi possível salvar os prazos.'),
    });
  }

  protected saveMatrix(): void {
    if (this.matrix().length !== 12 || this.saving()) return;
    this.saving.set('matrix');
    this._config.updatePriorityMatrix({ cells: this.matrix() }).subscribe({
      next: (r) => {
        this.matrix.set(r.cells.map((c) => ({ ...c })));
        this.matrixMeta.set({ at: r.updatedAt, by: r.updatedBy });
        this._rules.applyMatrix(r);
        this._ok('Matriz de prioridade salva. Vale para as próximas triagens.');
      },
      error: (e) => this._err(e, 'Não foi possível salvar a matriz.'),
    });
  }

  protected saveOutbreak(): void {
    if (this.outbreakError() || this.saving()) return;
    this.saving.set('outbreak');
    this._config.updateOutbreak(this.outbreak()).subscribe({
      next: (r) => {
        this.outbreak.set({ ...r });
        this._rules.applyOutbreak(r);
        this._ok('Regra de surto salva.');
      },
      error: (e) => this._err(e, 'Não foi possível salvar a regra de surto.'),
    });
  }

  private _ok(msg: string): void {
    this.saving.set(null);
    this._toast.show(msg);
  }

  private _err(e: unknown, fallback: string): void {
    this.saving.set(null);
    this._toast.show(errorMessage(e, fallback), 'error');
  }

  private _fail(e: unknown, done: () => void): void {
    this._toast.show(errorMessage(e, 'Não foi possível carregar as regras configuradas.'), 'error');
    done();
  }
}
