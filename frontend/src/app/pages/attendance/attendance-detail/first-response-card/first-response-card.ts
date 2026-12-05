import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { IFirstResponse } from '../../../../models';
import { fmtDateTime } from '../../../../utils/dates';

@Component({
  selector: 'app-first-response-card',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './first-response-card.html',
})
export class FirstResponseCard {
  readonly response = input<IFirstResponse | null>(null);
  protected readonly dt = fmtDateTime;
}