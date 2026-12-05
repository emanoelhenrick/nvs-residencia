import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { SessionStore } from '../../../../core/session/session.store';
import { ITicket } from '../../../../models';
import { TicketsService } from '../../../../services/tickets.service';
import { Callout } from '../../../../shared/callout/callout';
import { ChildTicketCard } from './child-ticket-card/child-ticket-card';
import { GroupDecisionCard } from './group-decision-card/group-decision-card';
import { LinkChildrenModal } from './link-children-modal/link-children-modal';

@Component({
  selector: 'app-incident-view',
  imports: [Callout, GroupDecisionCard, ChildTicketCard, LinkChildrenModal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './incident-view.html',
  styles: [':host { display: flex; flex-direction: column; gap: 16px; }'],
})
export class IncidentView {
  private readonly _ticketsService = inject(TicketsService);
  private readonly _session = inject(SessionStore);

  readonly ticket = input.required<ITicket>();
  protected readonly children = signal<ITicket[]>([]);
  protected readonly loaded = signal(false);
  protected readonly linking = signal(false);

  /** Vincular novos filhos: mesmos perfis que confirmam agrupamentos na triagem. */
  protected readonly canLink = computed(() => {
    const role = this._session.role();
    return role === 'TRIAGE_AGENT' || role === 'LEADER';
  });

  constructor() {
    effect(() => {
      const id = this.ticket().id;
      untracked(() => this._loadChildren(id));
    });
  }

  protected onLinked(): void {
    this.linking.set(false);
    this._loadChildren(this.ticket().id);
  }

  private _loadChildren(id: string): void {
    this._ticketsService.list({ parentId: id }).subscribe({
      next: (list) => {
        this.children.set(list);
        this.loaded.set(true);
      },
      error: () => this.loaded.set(true),
    });
  }
}
