import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environment/enviroment';
import {
  IOutbreakConfig,
  IPriorityMatrix,
  ISlaMetrics,
  ISlaMetricsQuery,
  ISlaPolicies,
  ITeam,
} from '../models';

/** Regras configuráveis (/config), indicadores (/metrics) e cadastros de apoio. Só HTTP. */
@Injectable({ providedIn: 'root' })
export class ConfigService {
  private readonly _http = inject(HttpClient);
  private readonly _api = environment.api;

  priorityMatrix(): Observable<IPriorityMatrix> {
    return this._http.get<IPriorityMatrix>(`${this._api}/config/priority-matrix`);
  }

  updatePriorityMatrix(body: IPriorityMatrix): Observable<IPriorityMatrix> {
    return this._http.put<IPriorityMatrix>(`${this._api}/config/priority-matrix`, body);
  }

  slaPolicies(): Observable<ISlaPolicies> {
    return this._http.get<ISlaPolicies>(`${this._api}/config/sla-policies`);
  }

  updateSlaPolicies(body: ISlaPolicies): Observable<ISlaPolicies> {
    return this._http.put<ISlaPolicies>(`${this._api}/config/sla-policies`, body);
  }

  outbreak(): Observable<IOutbreakConfig> {
    return this._http.get<IOutbreakConfig>(`${this._api}/config/outbreak`);
  }

  updateOutbreak(body: IOutbreakConfig): Observable<IOutbreakConfig> {
    return this._http.put<IOutbreakConfig>(`${this._api}/config/outbreak`, body);
  }

  slaMetrics(query: ISlaMetricsQuery = {}): Observable<ISlaMetrics> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(query))
      if (value) params = params.set(key, String(value));
    return this._http.get<ISlaMetrics>(`${this._api}/metrics/sla`, { params });
  }

  teams(): Observable<ITeam[]> {
    return this._http.get<ITeam[]>(`${this._api}/teams`);
  }
}
