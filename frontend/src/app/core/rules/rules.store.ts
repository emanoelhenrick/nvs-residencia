import { Injectable, inject, signal } from '@angular/core';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import {
  OUTBREAK_RULE,
  PRIORITY_MATRIX,
  SLA_PARAMS,
} from '../../constants/sla.constants';
import { IOutbreakConfig, IPriorityMatrix, ISlaPolicies } from '../../models';
import { ConfigService } from '../../services/config.service';

/**
 * Carrega as regras configuráveis do servidor e aplica sobre as constantes usadas pelas telas
 * (SLA_PARAMS, PRIORITY_MATRIX, OUTBREAK_RULE). Se a API falhar, ficam os valores padrão.
 * `version` muda a cada aplicação para que telas com computed() possam reagir.
 */
@Injectable({ providedIn: 'root' })
export class RulesStore {
  private readonly _config = inject(ConfigService);
  readonly version = signal(0);
  readonly loaded = signal(false);

  load(): void {
    forkJoin({
      sla: this._config.slaPolicies().pipe(catchError(() => of(null))),
      matrix: this._config.priorityMatrix().pipe(catchError(() => of(null))),
      outbreak: this._config.outbreak().pipe(catchError(() => of(null))),
    }).subscribe(({ sla, matrix, outbreak }) => {
      if (sla) this.applySla(sla);
      if (matrix) this.applyMatrix(matrix);
      if (outbreak) this.applyOutbreak(outbreak);
      this.loaded.set(true);
    });
  }

  applySla(body: ISlaPolicies): void {
    for (const p of body.policies ?? []) {
      const target = SLA_PARAMS[p.priority];
      if (!target) continue;
      target.tmr = p.tmrMinutes;
      target.tms = p.tmsMinutes;
      if (p.coverage) target.coverage = p.coverage;
    }
    this._bump();
  }

  applyMatrix(body: IPriorityMatrix): void {
    for (const c of body.cells ?? []) {
      const row = PRIORITY_MATRIX[c.severity];
      if (row) row[c.urgency] = c.priority;
    }
    this._bump();
  }

  applyOutbreak(body: IOutbreakConfig): void {
    OUTBREAK_RULE.minTickets = body.minTickets;
    OUTBREAK_RULE.windowMin = body.windowMinutes;
    this._bump();
  }

  private _bump(): void {
    this.version.update((v) => v + 1);
  }
}
