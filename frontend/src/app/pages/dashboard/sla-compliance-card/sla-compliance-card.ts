import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ISlaDimension, ISlaMetrics } from '../../../models';
import { ConfigService } from '../../../services/config.service';
import { fmtDur } from '../../../utils/dates';

type Period = 7 | 30 | 90;

/** Cumprimento de TMR/TMS apurado pela API (/metrics/sla), geral e por prioridade/equipe. */
@Component({
  selector: 'app-sla-compliance-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card" style="margin-top: 16px">
      <div class="row-between" style="gap: 12px; flex-wrap: wrap">
        <h2>Cumprimento de SLA (apurado)</h2>
        <select
          class="select"
          style="max-width: 160px"
          aria-label="Período"
          [value]="period()"
          (change)="setPeriod($any($event.target).value)"
        >
          <option value="7">Últimos 7 dias</option>
          <option value="30">Últimos 30 dias</option>
          <option value="90">Últimos 90 dias</option>
        </select>
      </div>
      @if (error()) {
        <p class="muted">Não foi possível carregar os indicadores de SLA.</p>
      } @else if (data(); as d) {
        <p class="hint" style="margin: 4px 0 14px">
          {{ d.overall.ticketCount }} chamados no período · TMR {{ pct(d.overall.tmrCompliancePercent) }}
          no prazo ({{ d.overall.tmrViolationCount }} violações) · TMS
          {{ pct(d.overall.tmsCompliancePercent) }} no prazo ({{ d.overall.tmsViolationCount }}
          violações)
        </p>
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>{{ view() === 'priority' ? 'Prioridade' : 'Equipe' }}</th>
                <th>Chamados</th>
                <th>TMR no prazo</th>
                <th>TMR médio</th>
                <th>TMS no prazo</th>
                <th>TMS médio</th>
              </tr>
            </thead>
            <tbody>
              @for (r of rows(d); track r.value) {
                <tr>
                  <td>{{ r.value }}</td>
                  <td>{{ r.ticketCount }}</td>
                  <td>{{ pct(r.tmrCompliancePercent) }} ({{ r.tmrCompliantCount }}/{{ r.tmrMeasuredCount }})</td>
                  <td>{{ avg(r.avgTmrMinutes) }}</td>
                  <td>{{ pct(r.tmsCompliancePercent) }} ({{ r.tmsCompliantCount }}/{{ r.tmsMeasuredCount }})</td>
                  <td>{{ avg(r.avgTmsMinutes) }}</td>
                </tr>
              } @empty {
                <tr><td colspan="6" class="muted">Sem chamados no período.</td></tr>
              }
            </tbody>
          </table>
        </div>
        <div class="row" style="gap: 8px; margin-top: 12px">
          <button type="button" class="btn" [class.btn-primary]="view() === 'priority'" (click)="view.set('priority')">
            Por prioridade
          </button>
          <button type="button" class="btn" [class.btn-primary]="view() === 'team'" (click)="view.set('team')">
            Por equipe
          </button>
        </div>
      } @else {
        <p class="muted" role="status">Carregando…</p>
      }
    </section>
  `,
})
export class SlaComplianceCard implements OnInit {
  private readonly _config = inject(ConfigService);

  protected readonly period = signal<Period>(30);
  protected readonly view = signal<'priority' | 'team'>('priority');
  protected readonly data = signal<ISlaMetrics | null>(null);
  protected readonly error = signal(false);

  ngOnInit(): void {
    this._load();
  }

  protected setPeriod(raw: string): void {
    this.period.set(Number(raw) as Period);
    this._load();
  }

  protected rows(d: ISlaMetrics): ISlaDimension[] {
    return this.view() === 'priority' ? d.byPriority : d.byTeam;
  }

  protected pct(v: number | null | undefined): string {
    return v == null ? '—' : `${Math.round(v)}%`;
  }

  protected avg(v: number | null): string {
    return v == null ? '—' : fmtDur(Math.round(v));
  }

  private _load(): void {
    // A API espera datas ISO (yyyy-MM-dd), sem horário.
    const day = (d: Date) =>
      `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    const to = new Date();
    const from = new Date(to.getTime() - this.period() * 86_400_000);
    this.data.set(null);
    this.error.set(false);
    this._config.slaMetrics({ from: day(from), to: day(to) }).subscribe({
      next: (d) => this.data.set(d),
      error: () => this.error.set(true),
    });
  }
}
